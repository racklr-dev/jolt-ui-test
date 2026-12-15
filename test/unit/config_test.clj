;; Config profile suite (T7.7): defaults, :ci merge, precedence, no leak.
(ns unit.config-test
  (:require [ui_test.config :as c]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(check "defaults reporter" :console (:reporter c/defaults))
(check "defaults timeout" 5000 (:timeout-ms c/defaults))
(check "ci timeout" 10000 (:timeout-ms (c/config :ci)))
(check "ci retries" 1 (:retries (c/config :ci)))
(check "ci capture" :on-fail (:capture (c/config :ci)))
(check "opts win" :junit (:reporter (c/config :ci {:reporter :junit})))
(check "unknown profile = defaults" (:timeout-ms c/defaults) (:timeout-ms (c/config :nope)))
(check "no leak" 5000 (:timeout-ms c/defaults))

(println "config ok")
