;; Drives hyperjay's real Create VM wizard through the event-stream harness:
;; Next x6 then Create, asserting the screen routes to :display and the
;; wizard resets. Uses the committed stream fixture shape.
(ns ui_test.hyperjay-stream-test
  (:require [ui_test.protocol :as p]
            [ui_test.runner :as r]
            [ui_test.adapters.headless :as hd]
            hyperjay-ui-test))

(defn check [label ok] (when-not ok (println "FAIL" label) (System/exit 1)) (println "PASS" label))

(hyperjay-ui-test/reset!)
(let [steps (concat (repeat 6 {:do :click :target {:test-id :wiz-next}})
                    [{:do :click :target {:test-id :wizard-create}}])]
  (let [res (r/run-case {:name "hj-wizard" :surface :headless :view :hyperjay/create-vm :steps steps}
                        (hd/new-headless) {:reset hyperjay-ui-test/reset!})]
    (check "wizard case passed" (= :passed (:status res)))))

;; direct state assertion via the registered state-fn
(hyperjay-ui-test/reset!)
(let [ad (hd/new-headless)
      ctx (p/start ad {:view :hyperjay/create-vm})]
  (doseq [_ (range 6)] (p/perform ad ctx {:verb :click :target {:test-id :wiz-next}}))
  (check "six nexts reach step 6" (= 6 (p/read ad ctx {:what :state :path [:step]})))
  (p/perform ad ctx {:verb :click :target {:test-id :wizard-create}})
  (check "create routes to display" (= :display (p/read ad ctx {:what :state :path [:screen]})))
  (p/stop ad ctx))

(println "hyperjay wizard stream: OK")
