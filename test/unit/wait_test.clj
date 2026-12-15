;; Waits suite (T7.9): polling, timeout, interval, idle. Pure, no browser.
(ns unit.wait-test
  (:require [ui_test.wait :as w]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(defn throws? [f] (try (do (f) false) (catch Exception _ true)))

(check "wait-for immediate" :passed (w/wait-for (fn [] true)))
(check "wait-until passed" :passed (w/wait-until (fn [] :passed)))
(check "wait-idle" :passed (w/wait nil nil {:wait :wait-idle}))

;; timeout: predicate never true, short timeout -> throws
(check "timeout throws" true
       (throws? #(w/wait-for (fn [] false) {:timeout-ms 60 :interval-ms 10})))

;; interval observed: predicate true on 2nd call, interval 10ms
(let [calls (atom 0)]
  (w/wait-for (fn [] (swap! calls inc) (>= @calls 2)) {:timeout-ms 1000 :interval-ms 10})
  (check "interval polls twice" true (>= @calls 2)))

(println "wait ok")
