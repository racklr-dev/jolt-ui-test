;; Ratom-driven sample app state: a ratom the state tier reads and watches
;; without any rendering. The app side just owns the atom; ui-test's
;; StateProvider answers read-state/watch-state against it.
(ns samples.ratom-state
  "Sample ratom-driven app state for the state-tier tests. Jolt has no
ratom, so the sample uses core atoms — same swap!/watch contract.")

(defn new-state
  "Fresh app state atom with a counter, a nested user map and an item vector."
  []
  (atom {:counter 0 :user {:name "jm"} :items ["a" "b"]}))

(defn bump! [st] (swap! st update :counter inc))

(defn rename! [st n] (swap! st assoc-in [:user :name] n))
