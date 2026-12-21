;; Runs spec/libpqq-parity.feature through tbd. Each Then/And line is a
;; concrete instance of the @covered-by-writ law it names.
(ns ui_test.parity-run
  (:require [tbd :as g]
            [ui_test.plan :as plan]
            [ui_test.trace :as tr]
            [ui_test.capture :as cap]))

(def step-defs
  [[#"^(?:Given|When|Then|And) a tree with two :a controls reports \[:a\] as duplicate$"
    (fn [] (= [:a] (plan/duplicate-test-ids [:div {:test-id :a} [:b {:test-id :a}] [:c {:test-id :b}]])))]
   [#"^(?:Given|When|Then|And) a uniquely-named tree reports no duplicates$"
    (fn [] (empty? (plan/duplicate-test-ids [:div {:test-id :a} [:b {:test-id :b}]])))]
   [#"^(?:Given|When|Then|And) stripping an op-log removes every leading millis token$"
    (fn [] (every? #(not (re-find #"^\d" %))
                   (remove clojure.string/blank?
                     (clojure.string/split (tr/strip-timestamps "12 {:do :click}\n34 {:do :fill}") #"\n"))))]
   [#"^(?:Given|When|Then|And) stripping twice equals stripping once$"
    (fn [] (let [s "12 {:do :click}\n34 {:do :fill}"]
             (= (tr/strip-timestamps (tr/strip-timestamps s)) (tr/strip-timestamps s))))]
   [#"^(?:Given|When|Then|And) the recorded manifest's steps equal the capture buffer$"
    (fn [] (let [ops [{:do :click :target {:test-id :x}}]]
             (= ops (:steps (first (:cases (cap/recorded-manifest (atom ops))))))))]
   [#"^(?:Given|When|Then|And) the default case name is \"recorded\"$"
    (fn [] (= "recorded" (:name (first (:cases (cap/recorded-manifest (atom [])))))))]])

(g/run! step-defs "spec/libpqq-parity.feature")
