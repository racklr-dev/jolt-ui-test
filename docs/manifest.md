# Manifest reference

A manifest is an EDN file:

```edn
{:cases [{:name "login"          ; string, required
          :surface :bui          ; :cui :tui :gui :bui
          :steps [{:do :goto :url "http://localhost:3000"}
                  {:do :click :target {:sel :test-id :value "go"}}
                  {:expect :visible :target {:sel :css :value "#ok"}}
                  {:wait :wait-for :predicate (fn [] true)}]}]}
```

## Step forms

- `{:do verb ...}` — verb from `plan/verb-set`.
- `{:expect kw ...}` — kw from `plan/expect-set`.
- `{:wait kw ...}` — `:wait-for` `:wait-until` `:wait-idle`.
- `{:group [step*]}` — nested group.

## Overrides

`spec/prepare` takes `{:skip [case-name*] :surface kw :timeout-ms n}`:
skipped cases are dropped, `:surface` keeps only that surface, and
`:timeout-ms` is stamped onto kept cases. The CLI maps `--surface`,
`--filter` and `--profile` onto these.

## DSL equivalence

`ui_test.dsl` macros (`case`, `goto`, `click`, `expect`, `wait`,
`group`) expand to exactly these maps, so hand-written cases and
manifest cases are the same data.
