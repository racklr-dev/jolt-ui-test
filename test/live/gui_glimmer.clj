;; Live GUI suite (glimmer): drives the glimmer adapter over a sample app's
;; widget tree — click/fill/read end to end. Green in CI.
(ns live.gui-glimmer
  (:require [ui_test.adapters.gui.glimmer :as g]
            [ui_test.protocol :as p]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

;; sample app: a counter button and a name field
(def n (atom 0))
(def btn (atom {:id 1 :tag :button :props {:test-id :inc :text "inc"
                                           :on-click (fn [] (swap! n inc))}
                :children []}))
(def fld (atom {:id 2 :tag :field :props {:test-id :name :value ""} :children []}))
(def root (atom {:id 0 :tag :box :props {} :children [btn fld]}))
(def a (g/new-glimmer))
(def ctx {:root root})

(p/perform a ctx {:verb :click :target {:sel :test-id :value :inc}})
(p/perform a ctx {:verb :click :target {:sel :test-id :value :inc}})
(check "clicks" 2 @n)
(p/perform a ctx {:verb :fill :target {:sel :test-id :value :name} :text "jm"})
(check "fill" "jm" (p/read a ctx {:what :value :target {:sel :test-id :value :name}}))
(check "text" "inc" (p/read a ctx {:what :text :target {:sel :test-id :value :inc}}))
(check "count" 1 (p/read a ctx {:what :count :target {:sel :tag :value :button}}))
(println "live gui-glimmer OK")
