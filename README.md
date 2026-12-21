# ui-test

One test language for every Jolt UI surface — CUI, TUI, native GUI and BUI —
driven by the same selector-driven, capability-checked plan layer. Author tests
as Jolt macros or as a declarative EDN manifest; run them headless in CI; read a
deterministic trace and a console/EDN/JUnit report.

Built for ratom-driven glimmer apps: a **state tier** reads and watches the
reactive atoms with no rendering, and a **rendered tier** drives the real
process through a pty, widget tree or browser and asserts on what is on screen.

## Install

`deps.edn` pulls `jolt-pty` and `glimmer`; `racklr-dev/glimmer-tui` backs the TUI
demo. Jolt ≥ 0.8.34.

```sh
jolt -m ui_test.cli run --manifest test/fixtures/smoke.edn   # fake adapter, no deps
```

## 60-second quickstart

Write a case with the DSL, run it against the in-memory `fake` adapter:

```clojure
(require '[ui_test.dsl :refer [case click expect]])
(case "counter" :fake
  (click {:sel :test-id :value :inc})
  (expect :text {:target {:sel :test-id :value :count} :value "Count: 1"}))
```

Or as an EDN manifest and run it through the CLI:

```sh
jolt -m ui_test.cli run --manifest my.edn --reporter console
```

Recorded event streams replay the same way — a committed `.edn`/`.jimg` of ops
becomes one case:

```sh
jolt -m ui_test.cli stream spec/streams/hj_wizard.edn
```

See [docs/getting-started.md](docs/getting-started.md) for the full walkthrough.

## Surfaces and adapters

| Surface | Adapter        | Transport                       |
|---------|----------------|---------------------------------|
| `:cui`  | `adapters/cui` | plain process on a pty          |
| `:tui`  | `adapters/tui` | jolt-pty + screen model         |
| `:gui`  | `adapters/gui/glimmer`, `atspi`, `qt` | widget tree / FFI |
| `:bui`  | `adapters/bui/playwright`, `webdriver` | node driver over stdio |
| (test)  | `adapters/fake`| in-memory, for self-testing     |

## Demos

`examples/hello/` renders the same hello-world counter on all four surfaces;
`test/live/demos.clj` drives them and asserts they behave identically. See
[docs/demos.md](docs/demos.md).

## Event streams

A recorded run is a flat vector of ops you can commit and replay. `ui_test.stream`
loads an EDN or `.jimg` stream as one runner case; the CLI replays it:

```sh
jolt -m ui_test.cli stream spec/streams/hj_wizard.edn   # exit 0 pass, 1 fail
jolt -m ui_test.cli stream examples/streams/counter.edn --adapter fake
```

`spec/wizard.edn` is the Create-VM wizard as data — step order, nav test-ids and
the happy path — so adding a step is a data edit. `test/ui_test/wizard_fixture_test.clj`
drives it headless and asserts the fixture matches the app's real step order.

## Docs

- [getting-started.md](docs/getting-started.md) — first test, DSL and EDN
- [architecture.md](docs/architecture.md) — layers, adapter SPI, capabilities
- [api.md](docs/api.md) — per-namespace reference
- [demos.md](docs/demos.md) — running the hello-world demos
- [faraday-example.md](docs/faraday-example.md) — a real app end to end
- [manifest.md](docs/manifest.md), [selectors.md](docs/selectors.md),
  [adapter-guide.md](docs/adapter-guide.md), [headless-gui.md](docs/headless-gui.md)
