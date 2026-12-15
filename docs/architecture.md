# Architecture

Four strictly separated layers. The plan layer is pure data; everything above it
is authoring, everything below is transport.

```
Test authoring   dsl macros        |        EDN manifest
                         \        /
                          v      v
Plan layer        plan.clj  — case/step normalization, capability validation,
                              fixture expansion. Pure data, no I/O.
                          |
Runner layer      runner.clj — lifecycle, sessions, waits, retries, tracing;
                  session.clj, wait.clj, trace.clj, report.clj
                          |
Adapter layer     protocol.clj — SurfaceAdapter + StateProvider; one impl per
                  surface (cui, tui, gui, bui, fake)
                          |
Transport         jolt-pty | libatspi FFI | glimmer widget tree | child-process
                  RPC (line-delimited EDN over stdio)
```

## One plan, two front doors

`dsl/case` expands to the same normalized step maps a manifest produces, so a
hand-written case and an EDN case are identical data by the time the runner sees
them. Validation (`plan/normalize-*`) runs at hand-off, not at macroexpansion —
a bad selector fails at plan time, never mid-run.

## The adapter SPI

`protocol.clj` defines two protocols:

- **SurfaceAdapter** — `surface-id`, `capabilities`, `start`, `stop`, `perform`,
  `read`. `capabilities` returns `{:verbs #{...} :selectors #{...} :state? bool
  :capture kw}`; the plan layer checks a step's verb/selector against it before
  running, so an unsupported op is rejected up front.
- **StateProvider** — `read-state`, `watch-state` for the state tier: read and
  watch reactive atoms with no rendering.

Each adapter is a record implementing both. The `fake` adapter is the reference
implementation and the framework's own test subject.

## Two testing tiers

- **State tier** (pure, fast): drive `StateProvider` against the app's ratoms —
  `expect-state`, `watch-state`. No process, no screen.
- **Rendered tier** (faithful): drive the real surface through `SurfaceAdapter`
  and assert on the char grid / widget tree / DOM. `test/live/demos.clj` is the
  cross-surface example.

## Headless and CI-first

TUI/CUI run on a pty at a fixed size; GUI runs headless via Xvfb or a virtual
compositor ([headless-gui.md](headless-gui.md)); BUI runs chromium through the
node driver. Traces and artifacts land in `artifacts/` for reproducibility.
