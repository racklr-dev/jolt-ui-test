# Adapter authoring guide

An adapter is a `ui_test.protocol/SurfaceAdapter`: one record per
surface technology (:cui, :tui, :gui, :bui, :fake).

## Required methods

- `surface-id` — the surface keyword.
- `capabilities` — `{:verbs #{...} :selectors #{...} :state? bool
:capture ...}`; must be a subset of `protocol/verb-set` and
`protocol/selector-set` or `valid-capabilities?` fails.
- `start` / `stop` — bring the surface up / tear it down without
hanging.
- `perform` — one action op `{:verb ... :target ...}`.
- `read` — one read query `{:what ...}`.

Optional: implement `StateProvider` (`read-state`, `watch-state`) for
ratom-driven UIs.

## Plan-time validation

`plan/validate-capabilities` rejects unsupported verbs, selectors and
`:state` expects before any step runs, naming the surface. Adapters do
not need to guard at runtime.

## BUI adapters

`adapters/bui/rpc.clj` speaks line-delimited EDN over child stdio;
`adapters/bui/playwright.clj` wraps the node driver
(`drivers/playwright_driver.js`); `adapters/bui/webdriver.clj` is the
no-node W3C fallback. Targets are `{:sel :css|:test-id|:role :value}`.

## AT-SPI and CUI WASM adapters

`adapters/atspi/adapter.clj` drives a native CUI app through the
out-of-process cui-atspi-adapter and pyatspi (`drivers/atspi_driver.py`);
targets are `{:role :name :test-id}`. `adapters/cui_wasm/adapter.clj`
drives a CUI WASM page through the node Playwright driver with a
`window.__cui` semantic fallback (`:sem-id` targets, `:sem-tree` reads).
