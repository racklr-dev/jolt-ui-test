;; Unit spec for the headless glimmer-cui adapter + pixel-match assert:
;; mount hyperjay's bench offscreen, capture two frames, prove they are
;; pixel-identical (determinism) and that a different image fails.
(ns unit.headless-test
  (:require [ui_test.adapters.headless :as h]
            [ui_test.assert :as a]
            [ui_test.protocol :as p]))
(defn check [label ok]
  (when-not ok (println "FAIL" label) (System/exit 1))
  (println "PASS" label))
(def ad (h/new-headless))
(def ctx (p/start ad {:view :hyperjay/bench}))
(p/perform ad ctx {:verb :screenshot :path "/tmp/hj-a.png"})
(p/perform ad ctx {:verb :screenshot :path "/tmp/hj-b.png"})
(check "read :screenshot returns captured path"
       (= "/tmp/hj-b.png" (p/read ad ctx {:what :screenshot})))
(check "two frames pixel-identical" (= 0 (a/pixel-diff "/tmp/hj-a.png" "/tmp/hj-b.png" 0)))
(check "pixel-match passes when equal"
       (do (a/check ad ctx {:expect :pixel-match :value "/tmp/hj-a.png"}) true))
;; a deliberately different image must fail pixel-match
(spit "/tmp/hj-diff.png" "not-a-real-frame")
(check "pixel-match fails on different image"
       (try (a/check ad ctx {:expect :pixel-match :value "/tmp/hj-diff.png"}) false
            (catch Exception _ true)))
(p/stop ad ctx)
(println "headless unit: OK")
