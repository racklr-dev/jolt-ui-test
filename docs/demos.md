# Hello-world demos

`examples/hello/` renders the same counter — `Hello, glimmer!`, `Count: N`,
`+ 1` / `- 1` / `reset` — on all four surfaces, from one shared component
(`hello/app.clj`). `test/live/demos.clj` drives each through its adapter and
asserts they behave identically.

## Run a demo by hand

```sh
jolt examples/hello/cui.clj      # plain pty: type +1 / -1 / reset / quit
jolt examples/hello/tui.clj      # glimmer-tui on a terminal (needs TERM)
jolt examples/hello/gui.clj      # prints the widget tree headlessly
# BUI: open examples/hello/bui/index.html in a browser, or drive it via the
# node driver (see below).
```

## Run the cross-surface test

```sh
jolt test/live/demos.clj         # all four surfaces, 12 assertions
scripts/live-matrix.sh demos     # via the matrix runner
```

Expected: `PASS` for cui hello/count0/inc/reset, tui hello/count0, gui
inc/dec/reset, bui count0/inc/reset, then `live demos OK`.

## Per surface

| Surface | Demo            | Adapter driven        |
|---------|-----------------|-----------------------|
| CUI     | `cui.clj`       | `adapters/tui` (pty)  |
| TUI     | `tui.clj`       | `adapters/tui` (pty)  |
| GUI     | `gui.clj`       | `adapters/gui/glimmer`|
| BUI     | `bui/index.html`| `adapters/bui/rpc`    |

The TUI demo needs `TERM` set (the suite wraps it in `sh -c "TERM=xterm exec …"`);
the screen grid does not capture glimmer-tui's cursor-positioned paint, so the
suite asserts on raw `:stdout-contains` instead of region text.
