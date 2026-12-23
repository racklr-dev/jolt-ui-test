(ns run-features
  "Run every .feature under spec/ through tbd; fail only on :fail steps."
  (:require [tbd :as g]
    (:import [java.io File]))
  (:gen-class))

(defn -main [& [dir]]
  (let [summary (g/run! [] (or dir "spec"))]
    (when (pos? (:fail summary 0)) (System/exit 1))))
