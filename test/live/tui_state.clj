;; Live state-tier suite: a ratom-driven sample asserts state paths through
;; the Tui adapter's StateProvider — no rendering involved. Green in CI.
(ns live.tui-state
  (:require [ui_test.adapters.tui :as tui]
            [ui_test.protocol :as p]
            [ui_test.assert :as assert]
            [samples.ratom-state :as s]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(def st (s/new-state))
(def a (tui/new-tui))
(def ctx (p/start a {:argv ["sh" "-c" "sleep 5"] :state-atom st}))

(s/bump! st)
(assert/expect-state a ctx [:counter] 1)
(check "counter" 1 (p/read-state a ctx [:counter]))
(assert/expect-state a ctx [:user :name] "jm")
(check "nested" "jm" (p/read-state a ctx [:user :name]))
(check "vector" ["a" "b"] (p/read-state a ctx [:items]))

;; watch-state pushes the new value on change
(def w (p/watch-state a ctx [:counter]))
(s/bump! st)
(check "watch" 2 @w)

;; mismatch throws with expected vs actual
(check "mismatch-throws" true
       (try (do (assert/expect-state a ctx [:counter] 99) false)
            (catch Exception _ true)))

(p/stop a ctx)
(println "live tui-state OK")
