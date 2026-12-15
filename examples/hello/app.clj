;; hello.app — the shared hello-world counter, one UI on every surface.
;;
;; The same three reactive pieces (a count atom, +1/-1/reset handlers, and a
;; "Hello, glimmer!" / "Count: N" readout) are re-expressed per surface by the
;; runners in this directory: glimmer-tui (tui.clj), a plain pty program
;; (cui.clj), a glimmer widget tree (gui.clj) and an HTML page (bui/index.html).
;; test/live/demos.clj drives all four and asserts they behave the same.
(ns hello.app
  "Shared hello-world counter component and state, surface-independent.")

(def hello-text
  "The greeting line every surface renders verbatim."
  "Hello, glimmer!")

(defn count-text
  "The count readout line for a given n, identical on every surface."
  [n] (str "Count: " n))

(defn counter-component
  "Form-2 glimmer component: outer fn makes the reactive atom once, inner fn
  renders. The same hiccup renders through glimmer-tui, glimmer-gtk, or the
  widget-tree adapter — nothing here is surface-specific."
  []
  (let [count (atom 0)]
    (fn []
      [:vbox {:spacing 1 :margin 1}
       [:label {:label hello-text :test-id :hello}]
       [:label {:label (count-text @count) :test-id :count}]
       [:hbox {:spacing 1}
        [:button {:label "+ 1" :test-id :inc :on-click #(swap! count inc)}]
        [:button {:label "- 1" :test-id :dec :on-click #(swap! count dec)}]
        [:button {:label "reset" :test-id :reset :on-click #(reset! count 0)}]]])))
