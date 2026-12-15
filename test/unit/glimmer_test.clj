(ns unit.glimmer-test
  (:require [ui_test.adapters.gui.glimmer :as g]
            [ui_test.protocol :as p]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(defn w [tag props & children]
  (atom (merge {:id (rand-int 100000) :tag tag :props props
                :children (vec children)})))

(defn tree []
  (let [n (atom 0)
        btn (w :button {:test-id :ok :text "OK" :on-click (fn [] (swap! n inc))})
        fld (w :field {:test-id :field :value ""})
        root (w :box {} btn fld)]
    [root n]))

(let [[root n] (tree)]
  (check "select-test-id" :button (:tag @(g/select root {:sel :test-id :value :ok})))
  (check "text" "OK" (g/text-of (g/select root {:sel :test-id :value :ok})))
  (check "count" 1 (p/read (g/new-glimmer) {:root root} {:what :count :target {:sel :test-id :value :ok}}))
  (p/perform (g/new-glimmer) {:root root} {:verb :click :target {:sel :test-id :value :ok}})
  (check "click" 1 @n)
  (p/perform (g/new-glimmer) {:root root} {:verb :fill :target {:sel :test-id :value :field} :text "hi"})
  (check "fill" "hi" (p/read (g/new-glimmer) {:root root} {:what :value :target {:sel :test-id :value :field}}))
  (check "walk" 3 (count (cons root (g/walk root)))))
(println "glimmer ok")
