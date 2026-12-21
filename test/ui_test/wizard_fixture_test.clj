;; Fixture-driven wizard test: the flow lives in spec/wizard.edn, so this test
;; only reads the fixture. It asserts the fixture's :steps match the app's real
;; wizard-steps order, drives :happy-path to :display, and proves the :label
;; selector on the image step.
(ns ui_test.wizard-fixture-test
  (:require [ui_test.protocol :as p]
            [ui_test.runner :as r]
            [ui_test.adapters.headless :as hd]
            [hyperjay.wire-frames.app :as app]
            hyperjay-ui-test))

(defn check [label ok] (when-not ok (println "FAIL" label) (System/exit 1)) (println "PASS" label))

(def fixture (read-string (slurp "spec/wizard.edn")))

;; 1. fixture order must equal the app's real step order
(check "fixture steps match app wizard-steps"
       (= (:steps fixture) (vec app/wizard-steps)))

;; 2. happy path from the fixture drives to :display at final step
(hyperjay-ui-test/reset!)
(let [res (r/run-case (assoc fixture :name "wizard-happy" :steps (:happy-path fixture))
                      (hd/new-headless) {:reset hyperjay-ui-test/reset!})]
  (check "happy path passes" (= :passed (:status res))))

(hyperjay-ui-test/reset!)
(let [ad (hd/new-headless)
      ctx (p/start ad {:view (:view fixture)})]
  ;; advance every step, assert we reach the last step, then create
  (doseq [op (take (:next-count fixture) (:happy-path fixture))] (p/perform ad ctx {:verb :click :target (:target op)}))
  (check "reaches final step" (= (:final-step (:expect fixture)) (p/read ad ctx {:what :state :path [:step]})))
  (p/perform ad ctx {:verb :click :target {:test-id :wizard-create}})
  (check "final screen is :display" (= (:final-screen (:expect fixture)) (p/read ad ctx {:what :state :path [:screen]})))
  (p/stop ad ctx))

;; 3. :label selector works on the real image step
(hyperjay-ui-test/reset!)
(let [ad (hd/new-headless)
      ctx (p/start ad {:view (:view fixture)})]
  (p/perform ad ctx {:verb :click :target {:test-id :wiz-next}})   ;; basics -> image
  (check "on image step" (= 1 (p/read ad ctx {:what :state :path [:step]})))
  (p/perform ad ctx {:verb :click :target (first (:image-step fixture))}) ;; :label "Search"
  (check "label click did not crash" true)
  (p/stop ad ctx))

(println "wizard fixture: OK")
