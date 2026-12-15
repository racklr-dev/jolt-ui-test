(ns unit.runner-test)
(require (quote ui_test.runner) (quote ui_test.adapters.fake)
         (quote ui_test.protocol))
(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))
(def case {:name "smoke" :surface :fake
           :steps [{:do :goto :url "x"}
                   {:do :click :target {:test-id "save"}}
                   {:do :send-eof}
                   {:expect :exit-code :value 0}]})
(def factory (fn [c] (ui_test.adapters.fake/new-fake {:elements [{:test-id "save" :role :button}]})))
(let [r (ui_test.runner/run-case case (factory case))]
  (check "case passed" :passed (:status r))
  (check "step statuses" [:passed :passed :passed :passed] (map :status (:steps r)))
  (check "durations recorded" true (every? #(>= (:duration-ms %) 0) (:steps r))))
(let [bad (assoc-in case [:steps 3 :value] 1)
      r (ui_test.runner/run-case bad (factory bad))]
  (check "case failed" :failed (:status r))
  (check "failed step" :failed (:status (nth (:steps r) 3)))
  (check "error message" true (boolean (re-find #"expected 1 got 0" (:error (nth (:steps r) 3))))))
(let [r (ui_test.runner/run-manifest {:cases [case]} factory)]
  (check "manifest run-id" true (string? (:run-id r)))
  (check "manifest results" 1 (count (:results r))))
