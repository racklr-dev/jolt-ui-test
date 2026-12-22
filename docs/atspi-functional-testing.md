# AT-SPI functional testing: architecture, boundaries, and how to run it

This is the guide to testing a **native CUI app** (hyperjay) end-to-end through
AT-SPI, using `jolt-ui-test` as the harness. It explains *why* the stack is
shaped the way it is, *where each piece lives*, and *how to bring it up and run
it*. The short version: CUI stays dependency-free C99, the AT-SPI bridge is a
separate Rust process, and `jolt-ui-test` is a surface-agnostic harness that
knows nothing about any one app.

## 1. The three libraries and their boundaries

```
┌─ CUI (C99 core + one Rust tool) ────────────────────────────────┐
│  cui_button(...), cui_input(...)  … every frame                 │
│    ↓ semantic registry (CUI core): stable id, role, name,       │
│      state, bounds — emitted as SNAP frames on a Unix socket    │
│  tools/cui-atspi-adapter/  (Rust: AccessKit + accesskit_unix)   │
│    ↓ reads SNAP, mirrors the tree to AT-SPI; ACT frames go back │
└─────────────────────────────────────────────────────────────────┘
            ↓ AT-SPI desktop (org.a11y.atspi.Registry)
┌─ jolt-ui-test (generic harness) ────────────────────────────────┐
│  drivers/atspi_driver.py   pyatspi tree-walk, :find/:invoke/:read│
│  drivers/atspi_driver.sh   env wrapper (nix paths + bus addrs)  │
│  src/ui_test/adapters/atspi/adapter.clj  SurfaceAdapter (:atspi)│
│  src/ui_test/runner.clj, cli.clj  run a manifest against it     │
└─────────────────────────────────────────────────────────────────┘
            ↑ runs the app's own manifest
┌─ hyperjay (the app) ────────────────────────────────────────────┐
│  spec/hyperjay_manifest.edn  the UI cases to test (:atspi etc.) │
└─────────────────────────────────────────────────────────────────┘
```

The rule that keeps this clean:

- **CUI** owns the *semantic wire format* (SNAP/ACT) and the *AT-SPI bridge*. It
  never links Rust into the app and never talks D-Bus itself — that is the freyr
  pattern the design doc (`CUI-FUNCTIONAL-TESTING.md`) prescribes.
- **jolt-ui-test** owns the *harness*: drivers, SurfaceAdapters, runner, CLI. It
  is surface-agnostic and holds **no app-specific files**.
- **hyperjay** owns *its own* test manifest. An app's UI cases live with the
  app, not in the harness. (`spec/hyperjay_manifest.edn` used to sit in
  jolt-ui-test; it now lives in `hyperjay/spec/`.)

## 2. Why the bridge is Rust

`CUI-FUNCTIONAL-TESTING.md` §1–2 is explicit: do not make CUI depend on
Rust/AccessKit; keep CUI dependency-free and put the adapter outside, exactly
like freyr. The native bridge therefore uses the **AccessKit** ecosystem —
`accesskit` + `accesskit_unix` — which is Rust. So:

- `tools/cui-atspi-adapter/src/lib.rs` — the *pure* mapping: `parse_snap`
  (wire → `SemNode`), `role_of` (CUI role → AccessKit role), `apply_state`, and
  `build_update` (`SemNode[]` → an AccessKit `TreeUpdate`). No I/O, no D-Bus.
- `tools/cui-atspi-adapter/src/main.rs` — the *process*: connects to the app's
  accessibility socket, feeds frames to `accesskit_unix::Adapter`, and writes ACT
  frames back.

Keeping the mapping in `lib.rs` and the transport in `main.rs` is the separation
of concerns *inside* the adapter: the tree-shaping logic is testable on its own
(see `tests/gates.rs`) and the socket/D-Bus wiring is the only part that needs a
live bus.

Two invariants `build_update` must hold, both learned the hard way:

1. **No orphan nodes.** CUI emits a *flat* list of top-level widgets (each with
   `parent == 0`), not one rooted tree. `build_update` therefore synthesizes a
   `Role::Window` root (fixed id `0`) that owns every top-level node, so every
   node is reachable from the tree root. A node whose parent is missing from the
   snapshot is also hung off the synthetic root rather than dropped.
2. **No rootless first frame.** `request_initial_tree` returns `None` while the
   snapshot is empty, so `accesskit_consumer` never builds a `Tree` whose root id
   is absent from the node list. The adapter stays *Pending* until a real SNAP
   arrives.

## 3. The AT-SPI activation gate (the gotcha)

`accesskit_unix` does not register on the desktop immediately. Its event loop
watches `org.a11y.Status.IsEnabled` on the *session* bus and only builds the
AT-SPI bus (and embeds the app on the desktop) when that flips **true**. It is a
*signal* gate, not a property read, so:

- With `IsEnabled = false` (the default on a bare bus), the adapter never embeds
  and `pyatspi`'s desktop reports **0 children** — this was the original
  `{:found false}`.
- To bring it up: start the app, start the adapter, then toggle
  `IsEnabled` false→true on the session bus. The change signal activates the
  adapter, which registers and embeds.

```sh
# session bus that carries org.a11y.Bus (here /tmp/atspi-bus)
gdbus call --address unix:path=/tmp/atspi-bus --dest org.a11y.Bus \
  --object-path /org/a11y/bus \
  --method org.freedesktop.DBus.Properties.Set org.a11y.Status IsEnabled '<true>'
```

The real a11y bus (where the desktop lives) is whatever `org.a11y.Bus.GetAddress`
returns — here `unix:path=/run/user/1000/at-spi/bus`.

## 4. The driver and the env wrapper

`drivers/atspi_driver.py` is a zero-dependency EDN-over-stdio driver. Verbs:

- `:find {:role :name :test-id}` — walk `pyatspi.Registry.getDesktop(0)`, return
  the first match plus a handle.
- `:invoke {:handle :action :text :value}` — `do_action`.
- `:read {:handle :what}` — `:text` / `:value` / `:state`.

It uses `acc.get_state_set()` (pyatspi has no `get_state()`).

Because pyatspi lives in the nix store and needs typelibs and bus addresses,
`drivers/atspi_driver.sh` is the env wrapper the manifest uses as `:argv`. It
exports `PYTHONPATH` (pyatspi + pygobject), `GI_TYPELIB_PATH` (Atspi + DBus +
GLib + Gio), `LD_LIBRARY_PATH` (libatspi), `DBUS_SESSION_BUS_ADDRESS` and
`AT_SPI_BUS`, then `exec`s the driver. Every value is overridable via a
`UI_TEST_ATSPI_*` env var.

## 5. Running it

The app must be running and emitting SNAP frames, the adapter connected, and
`IsEnabled` toggled true (section 3). Then run the app's manifest through the
harness:

```sh
cd jolt-ui-test
jolt src/ui_test/cli.clj run --manifest ../hyperjay/spec/hyperjay_manifest.edn \
  --filter atspi-native-buttons
# → atspi-native-buttons [:atspi] passed
```

Direct driver probe (no harness):

```sh
printf '{:id 1 :verb :find :args {:name "Save"}}\n' | bash drivers/atspi_driver.sh
# → {:id 1 :result {:found true :handle 0 :name "Save" :role "button" :state []}}
```

## 6. Where things live (separation-of-concerns map)

| Concern | File | Library |
|---|---|---|
| Semantic wire format (SNAP/ACT) | CUI core accessibility registry | CUI |
| Wire → AccessKit mapping (pure) | `tools/cui-atspi-adapter/src/lib.rs` | CUI |
| Socket/D-Bus transport process | `tools/cui-atspi-adapter/src/main.rs` | CUI |
| pyatspi tree-walk driver | `drivers/atspi_driver.py` | jolt-ui-test |
| Env wrapper (nix paths, buses) | `drivers/atspi_driver.sh` | jolt-ui-test |
| `:atspi` SurfaceAdapter | `src/ui_test/adapters/atspi/adapter.clj` | jolt-ui-test |
| Runner / CLI | `src/ui_test/runner.clj`, `cli.clj` | jolt-ui-test |
| hyperjay's UI test cases | `spec/hyperjay_manifest.edn` | hyperjay |

Nothing in `jolt-ui-test` references hyperjay by name; the harness is pointed at
an app's manifest by path. That is the boundary to keep when adding new surfaces
or new apps.
