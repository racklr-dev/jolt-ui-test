# Getting started

This walkthrough authors the same counter test twice — once with the DSL macros,
once as an EDN manifest — runs it, and reads the report and trace.

## The app under test

A glimmer counter: a reactive `count` atom, `+ 1` / `- 1` / `reset` buttons, and
a `Count: N` readout. `examples/hello/` has it on every surface.

## 1. With the DSL

```clojure
(ns my.counter-test
  (:require [ui_test.dsl :refer [case click press expect wait]]))

(case "counter increments" :tui
  (spawn ["jolt" "examples/hello/tui.clj"])
  (wait :wait-for {:sel :contains :value "Count: 0"})
  (press {:sel :test-id :value :inc} :enter)
  (expect :text {:target {:sel :contains :value "Count: 1"}))
```

`case` expands to the same normalized step map a manifest produces; validation
runs when the runner is handed the case, not at macroexpansion.

## 2. As an EDN manifest

```edn
{:cases [{:name "counter increments" :surface :tui
          :steps [{:do :spawn :argv ["jolt" "examples/hello/tui.clj"]}
                  {:wait :wait-for :target {:sel :contains :value "Count: 0"}}
                  {:do :press :target {:sel :test-id :value :inc} :key :enter}
                  {:expect :text :target {:sel :contains :value "Count: 1"}}]}]}
```

Save as `counter.edn`. Both forms hit one runner.

## 3. Run it

Against the in-memory `fake` adapter (no process, no browser — fast, for
self-testing the plan):

```sh
jolt -m ui_test.cli run --manifest counter.edn --adapter :fake
```

Against a real surface:

```sh
jolt -m ui_test.cli run --manifest counter.edn --surface :tui --adapter :tui
```

## 4. Read the report and trace

`--reporter console` prints per-case pass/fail with diffs; `--reporter junit`
writes JUnit XML for CI; `--reporter edn` emits structured results. Every op is
recorded in `artifacts/` with before/after screen captures (`:capture :on-failure`
by default, see `uitest.edn`), so a red run is reproducible from its trace.

## Next

- [api.md](api.md) — every namespace with examples.
- [demos.md](demos.md) — run the hello-world apps by hand.
- [selectors.md](selectors.md) — how `:sel` targets resolve per adapter.
