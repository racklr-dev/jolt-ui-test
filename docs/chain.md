# The CUI functional-test chain

How a hyperjay wire-frame becomes a tested, accessible, screenshot-able screen,
repo by repo, bottom to top.

## 1. CUI  (this repo's sibling, `../CUI`, branch `feat/a11y`)
The C99 immediate-mode library. `feat/a11y` adds the pieces the test chain uses:
- `src/accessibility/cui_accessibility.c` + `cui_accessibility.h`: the semantic
  tree (role/name/test-id/state per node) and the out-of-process serve loop that
  publishes it on a unix socket (`CUI_ACCESSIBILITY_SOCKET`).
- `src/cui_controls.c` / `cui_actions.c`: `sem_record` for BUTTON and LINK so
  confirm/nav controls appear in the tree; `:disabled` and `:weight` opts carried
  into the semantic node.
- `web/site/js/runtime.js` + `web/tools/build.sh`: the wasm build path
  (`-DCUI_ACCESSIBILITY`) so a CUI app runs in the browser and still exposes the
  semantic tree to Playwright.

## 2. jolt-cui  (gitlibs `jlt-commons/cui-jolt`)
There is no `../jolt-cui` directory; the CUI↔Clojure binding lives in gitlibs as
`cui-jolt`. `cui.impl/encode!` marshals hiccup opts into the C struct. This is
where the opts-drift ClassCastException (Keyword→Number) surfaced when a keyword
landed in a numeric struct field — the fix point for widget opts.

## 3. glimmer-cui  (`../glimmer-cui`)
The reactive widget layer over CUI. `glimmer_cui/widgets.clj` `opts-ptr` builds
the per-widget opts struct (the crash site above); `core.clj` `run-app` pumps the
a11y wakeup when `CUI_ACCESSIBILITY_SOCKET` is set. Renders hyperjay's hiccup.

## 4. jolt-ui-test  (`../jolt-ui-test`)
The unified functional-test harness. One `SurfaceAdapter` per technology:
- `adapters/headless.clj` — walks the real hiccup semantic tree, fires
  `:on-click`/`:on-change`, reads `:text/:visible/:count/:value/:attr`, rejects
  clicks on `:disabled` controls, scopes to nested `:dialog`/`:sheet`.
- `adapters/atspi/adapter.clj` — drives a native CUI app through
  `drivers/atspi_driver.py` (pyatspi) over line-delimited EDN.
- `adapters/cui_wasm/adapter.clj` + `adapters/bui/playwright.clj` — the wasm
  Playwright path.
- `cli.clj` dispatches each manifest case by its own `:surface`.
- `runner.clj` runs cases, supports `:reset`, `:strict-warnings?`, capture.

## 5. hyperjay  (`../hyperjay`)
The app under test. `src/hyperjay/wire_frames/app.clj` is the wire-frame bench
(fleet, create-vm wizard, display). `spec/hyperjay_manifest.edn` names the
functional cases (`:cui`, `:cui-wasm`, `:atspi`) that jolt-ui-test runs.

## Run
From `../jolt-ui-test`:
`jolt -m ui_test.cli run --manifest ../hyperjay/spec/hyperjay_manifest.edn`
AT-SPI cases need `CUI_ACCESSIBILITY_SOCKET`, `AT_SPI_BUS`,
`DBUS_SESSION_BUS_ADDRESS` and a running hyperjay + `cui-atspi-adapter`.
