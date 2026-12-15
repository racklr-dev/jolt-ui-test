# Faraday as a real-world example

`faraday` is a glimmer-tui / datastar app; it is the advanced example beyond
hello-world. The pattern is the same as the demos: point a ui-test case at the
faraday entry point and assert on its rendered output or its reactive state.

## Rendered tier

```edn
{:cases [{:name "faraday boots" :surface :tui
          :steps [{:do :spawn :argv ["jolt" "-m" "faraday.core"]}
                  {:wait :wait-for :target {:sel :contains :value "faraday"}}
                  {:expect :visible :target {:sel :contains :value "chat"}}]}]}
```

Run with `jolt -m ui_test.cli run --manifest faraday.edn --surface :tui
--adapter :tui`.

## State tier

For a ratom-driven faraday session, expose the session atom as a `StateProvider`
and assert on it with no rendering:

```clojure
(expect-state :session :messages count 3)
```

See [architecture.md](architecture.md) for the two tiers and
[demos.md](demos.md) for the minimal hello-world version of the same flow.
