;; Trace artifact suite (T7.6): capture policy, op log, artifact files.
(ns unit.trace-test
  (:require [ui_test.trace :as t]
            [clojure.java.io :as io]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(def dir "target/trace_test")

;; capture policy
(check "always" true (t/capture? :always {:status :passed}))
(check "on-fail pass" false (t/capture? :on-fail {:status :passed}))
(check "on-fail fail" true (t/capture? :on-fail {:status :failed}))
(check "never" false (t/capture? :never {:status :failed}))

;; artifacts dir + op log + save
(let [d (t/artifacts-dir "run1" dir)]
  (check "dir exists" true (.isDirectory d))
  (t/log-op dir "run1" {:verb :click})
  (let [p (t/save-artifact dir "run1" "shot.txt" "data")]
    (check "artifact exists" true (.exists (io/file p)))
    (check "artifact content" "data" (slurp p))
    (check "op-log exists" true (.exists (io/file d "op-log.edn")))
    (check "op-log content" true (.contains (slurp (io/file d "op-log.edn")) ":click"))))

(println "trace ok")
