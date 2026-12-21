# API reference

One section per public namespace. Examples are runnable against the `fake`
adapter unless noted.

## ui_test.core
Public re-exports. `(require '[ui_test.core :as ui])` brings the common surface
into one namespace.

## ui_test.dsl
Macros expanding to normalized step maps.
- `(case "name" :surface & steps)` → `{:name :surface :steps [...]}`
- `(do-step :verb & kvs)`, `(goto url)`, `(click target)`, `(fill target text)`,
  `(type-text target text)`, `(press target key)`, `(hover target)`,
  `(select target value)`, `(resize w h)`, `(send-input text)`, `(send-eof)`,
  `(spawn argv)`, `(screenshot path)`
- `(expect kw & kvs)`, `(wait kw & kvs)`, `(group & steps)`

```clojure
(case "smoke" :fake (click {:sel :test-id :value :go}) (expect :visible {:target {:sel :test-id :value :go}}))
```

## ui_test.spec
EDN manifest loader + schema validation. `load-manifest` reads a file,
`prepare` applies overrides (`--surface`, `--filter`, `--tags`).

## ui_test.plan
Case/step normalization and capability validation. Pure data; `normalize-case`
and `check-capabilities` are what the runner calls.

## ui_test.runner
`run-manifest` executes cases against an adapter factory, returning per-case
results. Handles retries and fixture expansion.

## ui_test.session
Session binding, artifact dir, timeouts. Each run gets an isolated artifact
directory under `artifacts/`.

## ui_test.wait
Polling helpers: `wait-for` a predicate or a selector with a timeout and poll
interval.

## ui_test.assert
`expect-*` implementations with diff output: `:text`, `:visible`, `:value`,
`:count`, `:state`, screen `:line`/`:region`/`:cell`.

## ui_test.trace
Op log with before/after capture; writes the reproducible trace to `artifacts/`.

## ui_test.report
`render` with `:console`, `:edn`, `:junit` reporters.

## ui_test.cli
`jolt -m ui_test.cli run|list|stream`. Flags: `--manifest --surface --adapter
--filter --tags --artifacts --reporter --profile`. `--adapter` defaults to
`:fake` (run) and `:headless` (stream). `stream` takes a positional stream file
(EDN/.jimg) and exits 0 on pass, 1 on fail, 2 if no file.

## ui_test.stream
`load-stream` reads an EDN/.jimg event stream (bare op vector or
`{:surface :view :events [...]}`) as one runner case; `run-stream` runs it
against an adapter factory. See `examples/streams/counter.edn`.

## ui_test.config
Loads `uitest.edn`; profiles (e.g. `:ci`) override surfaces, timeouts, capture.

## ui_test.selector
Selector normalization + validation. Targets are `{:sel :css|:test-id|:role|
:line|:region|:contains|:tag :value ...}`; candidate duplicates are rejected.

## ui_test.ansi
ANSI strip/parse helpers used by the CUI/TUI adapters.

## Adapters
- `adapters/fake` — in-memory reference adapter; `(new-fake)`.
- `adapters/cui`, `adapters/tui` — pty surfaces; `(new-tui)`; reads `:screen-line`,
  `:region-text`, `:cell`, `:stdout-contains`, `:size`, `:exit-code`.
- `adapters/gui/glimmer` — widget-tree traversal; ctx `{:root atom}`; verbs
  `:click :fill`, reads `:text :value :count`.
- `adapters/gui/atspi`, `adapters/gui/qt` — FFI / object-name GUI backends.
- `adapters/bui/rpc` — `(start argv)`, `(call rpc verb args)`, `(close rpc)`;
  verbs `:goto :click :fill :type :press :screenshot :text :count :value
  :visible :attr :title`.
- `adapters/bui/playwright`, `adapters/bui/webdriver` — browser adapters.
- `adapters/pty` — jolt-pty wrapper; `adapters/screen` — cell grid + ANSI parser.
