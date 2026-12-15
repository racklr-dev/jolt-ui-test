;; Fixture lifecycle suite (T7.8): setup order, teardown reverse, runs on fail.
(ns unit.fixtures-test
  (:require [ui_test.fixtures :as f]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(defn throws? [th] (try (do (th) false) (catch Exception _ true)))

(def log (atom []))
(f/register! :a {:setup #(swap! log conj :a-setup) :teardown #(swap! log conj :a-down)})
(f/register! :b {:setup #(swap! log conj :b-setup) :teardown #(swap! log conj :b-down)})

;; order: setups in order, thunk, teardowns reverse
(reset! log [])
(f/run-with-fixtures [:a :b] #(swap! log conj :body))
(check "order" [:a-setup :b-setup :body :b-down :a-down] @log)

;; teardown runs even when thunk throws
(reset! log [])
(throws? #(f/run-with-fixtures [:a] #(throw (ex-info "x" {}))))
(check "teardown on fail" [:a-setup :a-down] @log)

;; teardown optional
(f/register! :c {:setup #(swap! log conj :c-setup)})
(reset! log [])
(f/run-with-fixtures [:c] #(swap! log conj :body))
(check "optional teardown" [:c-setup :body] @log)

;; register requires setup
(check "needs setup" true (throws? #(f/register! :d {:teardown identity})))

(println "fixtures ok")
