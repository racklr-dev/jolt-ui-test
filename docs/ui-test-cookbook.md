# ui_test cookbook

A case is `{:name :surface :view :steps [...]}` in a manifest EDN. Steps are `{:do}`, `{:expect}`, `{:wait}`.

- `:surface :headless` mounts a registered view offscreen.
- `:do :click :target {:test-id :wiz-next}` fires the node's `:on-click`.
- `:do :fill :target {:test-id :wiz-name} :text "x"` fires `:on-change`.
- `:expect :visible/:text/:count/:value/:attr :target {...}` reads the hiccup tree.
- `:expect :state :path [:screen] :value :display` reads the registered state-fn.
- `:wait :wait-until-state :path [:screen] :value :display :timeout-ms 2000` polls.
- Every clickable control needs a `:test-id` in app.clj.

Run: `jolt -m ui_test.cli run --manifest test/fixtures/hyperjay.edn --adapter headless`.
