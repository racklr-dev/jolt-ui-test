;; Reporter golden suite (T7.5): console/EDN/JUnit outputs parse and match.
(ns unit.report-test
  (:require [ui_test.report :as r]
            [clojure.edn :as edn]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(def run
  {:run-id "r1"
   :results [{:case "ok" :surface :cui :status :passed :steps []}
             {:case "bad" :surface :bui :status :failed
              :steps [{:status :failed :error "boom"}]}]})

;; console
(let [s (r/console run)]
  (check "console has ok" true (.contains s "ok"))
  (check "console has bad" true (.contains s "bad"))
  (check "console has error" true (.contains s "boom")))

;; edn round-trips
(check "edn round-trip" run (edn/read-string (r/edn run)))

;; junit structure
(let [x (r/junit run)]
  (check "junit testsuite" true (.contains x "<testsuite"))
  (check "junit testcase ok" true (.contains x "name=\"ok\""))
  (check "junit failure" true (.contains x "<failure"))
  (check "junit failure msg" true (.contains x "<failure message=\"boom\"/>")))

;; render dispatch
(check "render console" true (string? (r/render :console run)))
(check "render edn" true (string? (r/render :edn run)))
(check "render junit" true (string? (r/render :junit run)))

(println "report ok")
