# How libpqq relates to `racklr-dev/jolt-ui-test`

They are adjacent tools solving different halves of the same problem: **libpqq is a production UI library that makes its own widgets testable; jolt-ui-test is a cross-surface test framework that makes other apps testable.** The paper is still the best reference for two things jolt-ui-test doesn't have yet: a **capture mode** and a **named-object registry with modal scoping**. Those two are directly portable, independent of Qt and independent of CUI's missing a11y tree.

---

## 1. What libpqq is, in one line per module

| Module | What it does | Qt dependency |
|---|---|---|
| **Cells** | `Param<T>` (input cells) + `Cached<T>` / mass caches. Records what each computation reads; recomputes lazily on demand; global revision counter; no glitches in diamond graphs. | none |
| **Qdyn** | Enhanced Qt widgets (`QdynSpinBox`, `QdynLineEdit`, …) that bind to `Param<T>` via `Control<T>`. A global `remakeAll()` cycle refreshes visible views; views pull data lazily from caches. | Qt Widgets |
| **Qcr** | Every user interaction is logged as a plain-text command line to a named-object registry; a `Dispatcher` replays the log to drive the app through the same state sequence. Logs are editable → `.cmd` scripts → end-to-end tests. Warnings during replay are fatal. | Qt Widgets |

The important architectural move is the **layering**: pure data (`Cells`, no toolkit) → widget binding (`Qdyn`) → logging/replay (`Qcr`). Each layer can be used without the ones above it.

---

## 2. Structural mapping to jolt-ui-test

jolt-ui-test already has the same three-layer shape, just in Clojure and toolkit-agnostic:

| libpqq layer | jolt-ui-test counterpart | Notes |
|---|---|---|
| **Cells** — parameter + cache graph, no Qt | `ui_test.plan` / `assert` / `wait` / `selector` (pure, no process) + the app's own state atom | libpqq's "everything the computation reads must be a cell" ↔ jolt-ui-test's "everything a test observes must be in a registered `state-fn`" |
| **Qdyn** — widget binding, remake cycle | `ui_test.protocol/SurfaceAdapter` + `ui_test.adapters.headless` (view registry + state registry) + `glimmer` widget-tree adapter | both are the "make the widget tree observable" layer |
| **Qcr** — logger + dispatcher + replay | `ui_test.runner` + manifests (EDN cases) + `ui_test.trace` (op-log, artifacts) + `report` | **this is where jolt-ui-test is thinner than libpqq**: it has authored scripts (manifests) but no captured ones |
| **Cells' `OpaqueCell`** — stand-in for external state | `state-registry` entries registered by `hyperjay_ui_test` | both enforce: state that isn't registered is invisible to tests |
| **Qcr's `Dispatcher` registry + modal stack** | selector matching in the adapter | libpqq addresses by *name*; jolt-ui-test addresses by *selector* (`:test-id`, `:text`, `:role`) |
| **Qcr's "warning is fatal during replay"** | runner's "assert throws → step failed" | libpqq also fails on app-emitted warnings; jolt-ui-test doesn't yet |
| **Qdyn's `remakeAll()` pull model** | headless adapter evaluates the hiccup tree fresh each read | both are pull-based; no push/glitch problem |

So the layering is the same. The differences are in what sits in the top layer.

---

## 3. What to borrow — concrete, with how-tos

### 3.1 Capture mode (the missing half of Qcr)

libpqq's key usability claim: *"Every user interaction can be logged as a command and replayed, so that the full GUI can be tested automatically."* The Qcr flow is: run the app interactively → the logger writes `[time registry caller] [command]` lines → the human edits the log into a `.cmd` script → the dispatcher replays it as a test.

jolt-ui-test has manifests but no recorder: every case is hand-written. **Borrow the recorder:**

```clojure
;; ui_test.capture — wrap any SurfaceAdapter; every perform is teed to a manifest buffer
(defrecord Recording [inner buf]
  p/SurfaceAdapter
  (surface-id [_] (p/surface-id inner))
  (capabilities [_] (p/capabilities inner))
  (start [_ ctx] (p/start inner ctx))
  (stop [_ ctx] (p/stop inner ctx))
  (perform [_ ctx op]
    (swap! buf conj {:do (:verb op) :target (:target op) :text (:text op)})
    (p/perform inner ctx op))
  (read [_ ctx q] (p/read inner ctx q)))

(defn start-recording [inner]
  (let [buf (atom [])]
    {:adapter (Recording. inner buf) :buf buf}))
```

Run a manual session against the recording adapter, then `(spit "spec/recorded-session.edn" (pr-str @buf))`. That EDN is already a jolt-ui-test manifest — drop it into `:steps` and the run replays it. This is exactly the Qcr authoring loop, and it makes "write the test" collapse to "use the app once".

### 3.2 Named-object registry with a modal stack

libpqq's addressing model: every commandable object registers under a sanitized, unique name at construction; a **stack** of registries lets a modal dialog take over command routing while it's open. Duplicate names are fatal; `#` in a name becomes a unique integer. This is *more robust to layout/styling changes than selectors* — which is the paper's stated reason for capture-replay over visual testing.

jolt-ui-test's headless adapter can get most of this from the hiccup tree, using `:test-id` as the name:

- **Scope by modal**: when the tree contains a top-level `:dialog` / `:sheet`, restrict `find-nodes` to that subtree. (Currently selector matches anywhere in the tree, so a background `Cancel` button can be hit while a dialog is open.)
- **Require `:test-id` for every interactive control** (already a rule in the hyperjay remediation) — treat missing `:test-id` as a validation error in plan validation, not a runtime miss.
- **Unique-name check at plan time**: reject a manifest that would target two controls with the same `:test-id` in the same scope. libpqq makes duplicate names fatal; jolt-ui-test should do the same at `normalize-case` / `validate-capabilities` time.

The hiccup tree *is* libpqq's registry — no AT-SPI needed.

### 3.3 Strict-on-warning replay

libpqq: *"During script replay, any warning is immediately fatal, so that automated test runs do not silently continue past unexpected conditions."* App warnings (`qWarning()`) during replay also fail.

jolt-ui-test currently fails only on assertion mismatch. Add an **app-warning hook**: the app (hyperjay) emits `(ui-test/warn! ...)` from anywhere it would `qWarning` — e.g. an unknown profile, a manifest resolve miss, a bad OCI ref — and the runner treats any warning observed between steps as a failed step. This catches the exact class of bug that just bit you: *"Next is enabled on step 1 but the image was a bare tag"* is the kind of thing that would have been a silent warning. The paper's phrasing is the justification: replay must not silently run past a problem.

Also worth adding: the runner's `:retries` default is 0 — keep it. libpqq treats replay determinism as sacred: *"a dispatcher constructed with the name of a script to replay neither restores nor saves [settings]"* — the analogue is **reset app state between cases** and never persist. jolt-ui-test has `hyperjay_ui_test/reset!` but the runner doesn't call it; make the runner take a `:reset` fn and call it before each case.

### 3.4 Expected-log golden diff (framework self-test)

libpqq's CI compares replay log output against a committed `run_dialogs.cmd.log.expected`, after filtering timing lines. jolt-ui-test already has `ui_test.trace` writing `op-log.edn` and artifacts; add a `:golden-log` assertion: `(pixel-diff)`-style byte compare on the op-log after stripping timestamps. This is for testing the framework itself (does the recording adapter produce the same op sequence after a refactor?) — not for app tests. Cheap to add, catches adapter regressions.

### 3.5 Pull, not push — and a revision counter

libpqq's `Cached::yield()` validates against the global revision: *"a cache that was verified in the current revision serves its payload after a single integer comparison."* The lesson for `wait-until-state`: don't sleep-poll; expose a revision counter on the app state, bump it on every mutation, and have `wait-until-state` re-evaluate the predicate only when the revision changes (or immediately if the value already matches).

```clojure
;; app side
(defonce revision (atom 0))
(defn bump! [] (swap! revision inc))   ;; called in every swap! that changes observable state

;; wait.clj
(defn wait-until-state [ctx path expected step]
  ;; fast path: already equal
  ;; else: on each revision change, re-read; no fixed-interval sleep needed
  )
```

The paper also validates the pull model itself: push-based signals have the glitch problem; pull-based demand-driven evaluation does not. Tests should pull observable state, never subscribe to pushes.

### 3.6 `OpaqueCell` discipline → state-registry completeness

libpqq: *"whatever the remake function of a cache reads must be a cell, or must be represented by one; plain application state that is read without being observed is invisible to the dependency graph."* jolt-ui-test's analogue: any atom/state a test depends on must be registered via `register-state!`. Add a **debug dump** step (`:meta/dump-registry`, libpqq's `@ls`): list the registered state paths so a failing test can be diagnosed when a value is missing.

### 3.7 Meta steps

libpqq's scripts have `@ls` (list current registry, for diagnosis) and `@sleep t` (pause replay for a human observer). jolt-ui-test has no meta steps. Add:

```clojure
{:meta :list-targets}     ;; print current registered nodes/state paths to stderr
{:wait {:ms 250}}         ;; explicit pause (discouraged, but useful when a human is watching)
```

---

## 4. Where the analogy breaks

- **libpqq changes the app; jolt-ui-test doesn't.** Qcr requires the app to be built on `Qcr*` widgets and register names at construction. jolt-ui-test works with any surface through the adapter protocol — more general, but addressing depends on selectors instead of names. The fix (borrow 3.2) is to make `:test-id` the registry name.
- **libpqq has no assertions.** Its verification is "log diff after replay" plus unit tests on the dispatcher. jolt-ui-test's `:expect` steps are richer: state reads, text reads, counts. Don't regress toward log-only.
- **Qt widgets are semantic objects; CUI is immediate-mode.** Qcr captures at the widget level because every Qt widget is a named `QObject`. CUI has no objects — the equivalent registry is the hiccup tree with `:test-id`. That is exactly the "semantic tree" argument from the a11y thread: the tree already exists, it just needs to be walked and scoped. libpqq is *proof* that a named registry + replay is enough to test a whole GUI, without any platform accessibility API.
- **GPL.** libpqq is GPL-3.0. Reimplement the *semantics* (L1, the paper's own "reuse" option 1), don't copy code, if jolt-ui-test isn't GPL.

---

## 5. The one-sentence takeaway

libpqq is the Qt world's answer to "how do we test a real GUI end-to-end without brittle screenshots" — **named objects + recorded commands + strict replay** — and jolt-ui-test has all the surface adapters and assertions but is missing exactly those three mechanisms. Add a `Recording` adapter (~50 LOC), a per-dialog-scoped named registry from the hiccup tree, and a strict-on-warning replay mode, and jolt-ui-test reaches parity with Qcr while keeping its cross-surface generality. Neither mechanism depends on CUI shipping an accessibility tree — which is why this is the right thing to build now, regardless of issue #229. https://openresearchsoftware.metajnl.com/articles/10.5334/jors.739
