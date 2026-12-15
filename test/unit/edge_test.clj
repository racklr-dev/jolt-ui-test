;; Edge-case suite (T7.4): malformed manifests, capability rejection,
;; :overrides filtering, multi-surface selection. All pure, no browser.
(ns unit.edge-test
  (:require [ui_test.spec :as spec]
            [ui_test.plan :as plan]
            [ui_test.protocol :as p]
            [ui_test.adapters.fake :as fake]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(defn throws? [f] (try (do (f) false) (catch Exception _ true)))

(defn- load-edn [s] (spit "target/edge_tmp.edn" s) (spec/load-manifest "target/edge_tmp.edn"))

;; 1. bad manifest shape (through the public loader)
(check "non-map manifest" true (throws? #(load-edn "42")))
(check "no :cases" true (throws? #(load-edn "{}")))
(check "case no name" true (throws? #(load-edn "{ :cases [{:steps []}] }")))
(check "case no steps" true (throws? #(load-edn "{ :cases [{:name \"x\"}] }")))

;; 2. bad step / verb / expect
(check "step not map" true (throws? #(plan/normalize-step 7)))
(check "unknown verb" true (throws? #(plan/normalize-step {:do :fly})))
(check "unknown expect" true (throws? #(plan/normalize-step {:expect :taste})))
(check "empty step" true (throws? #(plan/normalize-step {})))

;; 3. capability rejection
(check "state rejected"
       true
       (throws? #(plan/validate-plan {:name "s" :surface :bui :steps [{:expect :state :path [:a]}]}
                                     {:verbs p/verb-set :selectors p/selector-set :state? false})))
(check "bad selector rejected"
       true
       (throws? #(plan/validate-plan {:name "s" :surface :bui :steps [{:do :click :target {:bogus "x"}}]}
                                     {:verbs p/verb-set :selectors #{:css} :state? false})))

;; 4. :overrides — skip + surface filter
(def m4 {:cases [{:name "a" :surface :cui :steps []}
                 {:name "b" :surface :bui :steps []}]})
(check "skip drops" ["b"] (mapv :name (:cases (spec/apply-overrides m4 {:skip ["a"]}))))
(check "surface keeps" ["b"] (mapv :name (:cases (spec/apply-overrides m4 {:surface :bui}))))
(check "timeout stamps" 99 (:timeout-ms (first (:cases (spec/apply-overrides m4 {:timeout-ms 99})))))

;; 5. multi-surface manifest filtered by surface
(check "multi-surface filter"
       1
       (count (:cases (spec/apply-overrides
                       {:cases [{:name "c1" :surface :cui :steps []}
                                {:name "c2" :surface :bui :steps []}]}
                       {:surface :cui}))))

(println "edge ok")
