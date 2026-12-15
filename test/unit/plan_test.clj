(ns unit.plan-test)
(require (quote ui_test.plan))
(defn- norm [x] (if (coll? x) (vec x) x))
(defn check [label expected got]
  (when (not= (norm expected) (norm got))
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))
(check "normalize do" {:do :click :target {:role :button}}
       (ui_test.plan/normalize-step {:do :click :target {:role :button}}))
(let [e (try (ui_test.plan/normalize-step {:do :clik}) (catch Exception e e))]
  (check "unknown verb throws" true (instance? Exception e))
  (check "verb path" [:do] (:path (ex-data e))))
(let [e (try (ui_test.plan/normalize-step {:expect :nope}) (catch Exception e e))]
  (check "unknown expect throws" true (instance? Exception e)))
(let [e (try (ui_test.plan/normalize-step {:group [{:do :x}]}) (catch Exception e e))]
  (check "group path" [:group 0 :do] (:path (ex-data e))))
(def caps {:verbs #{:click :fill} :selectors #{:role :name :text} :state? false})
(check "admissible plan" [] (ui_test.plan/validate-capabilities :tui caps [{:do :click :target {:role :button}}]))
(check "bad verb named" ["surface :tui does not support :hover (step 0)"]
       (ui_test.plan/validate-capabilities :tui caps [{:do :hover}]))
(check "bad selector named" ["selector :css unsupported by :tui (step 0)"]
       (ui_test.plan/validate-capabilities :tui caps [{:do :click :target {:css "#a"}}]))
(check "state gated" ["surface :bui does not support :state (step 0)"]
       (ui_test.plan/validate-capabilities :bui (assoc caps :state? false) [{:expect :state :path [:x]}]))
(let [e (try (ui_test.plan/validate-plan {:name "c" :surface :tui :steps [{:do :hover}]} caps) (catch Exception e e))]
  (check "validate-plan throws" true (instance? Exception e))
  (check "errors carried" ["surface :tui does not support :hover (step 0)"] (:errors (ex-data e))))
