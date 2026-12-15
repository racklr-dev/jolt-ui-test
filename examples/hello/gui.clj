;; hello.gui — the shared counter as a glimmer widget tree (the shape the
;; glimmer adapter walks): atoms of {:id :tag :props :children} whose :on-click
;; handlers swap the same reactive count. -main prints the tree headlessly.
(ns hello.gui
  "Hello-world counter as a glimmer widget tree for the glimmer adapter."
  (:require [hello.app :as app]))

(defn build-tree
  "A fresh widget tree: root box holding hello/count labels and inc/dec/reset
  buttons. Click handlers swap the shared :count atom."
  []
  (let [count (atom 0)]
    {:count count
     :root (atom {:id 0 :tag :box :props {}
                  :children [(atom {:id 1 :tag :label :props {:test-id :hello :text app/hello-text}})
                             (atom {:id 2 :tag :label :props {:test-id :count :text (app/count-text @count)}})
                             (atom {:id 3 :tag :button :props {:test-id :inc :text "+ 1" :on-click #(swap! count inc)}})
                             (atom {:id 4 :tag :button :props {:test-id :dec :text "- 1" :on-click #(swap! count dec)}})
                             (atom {:id 5 :tag :button :props {:test-id :reset :text "reset" :on-click #(reset! count 0)}})]})}))

(defn -main [& _] (println (:root (build-tree))))
