(ns unit.selector-test)
(require (quote ui_test.selector))
(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))
(check "valid role+name" {:role :button :name "Save"}
       (ui_test.selector/normalize {:role :button :name "Save"}))
(check "valid region" [10 4 30 3] (:region (ui_test.selector/normalize {:region [10 4 30 3]})))
(check "valid line+contains" 7 (:line (ui_test.selector/normalize {:line 7 :contains "ready"})))
(check "valid path" [:form :saving] (:path (ui_test.selector/normalize {:path [:form :saving]})))
(let [e (try (ui_test.selector/normalize {:css "#a" :bogus 1}) (catch Exception e e))]
  (check "unknown key throws" true (instance? Exception e))
  (check "error path exact" [:bogus] (:path (ex-data e))))
(let [e (try (ui_test.selector/normalize {:line "7"}) (catch Exception e e))]
  (check "bad line type throws" true (instance? Exception e)))
(let [e (try (ui_test.selector/normalize-many [{:text "a"} {:css 1}]) (catch Exception e e))]
  (check "normalize-many path" [:selectors 1 :css] (:path (ex-data e))))
(check "candidate dump" "ambiguous selector, 2 candidates:\n  [0] :role=:button\n  [1] :name=Save"
       (ui_test.selector/candidate-dump [{:role :button} {:name "Save"}]))
