;; Report layer: render a run map (runner output) as console text,
;; EDN, or JUnit XML. One entry point, render, by reporter keyword.
(ns ui_test.report
  "console | edn | junit reporters."
  (:require [clojure.string :as str]))

(defn- console-line
  [r]
  (str (:case r) " [" (:surface r) "] " (name (:status r))
       (when-let [e (some :error (:steps r))]
         (str " — " e))))

(defn console
  "Human-readable run summary; returns the string printed."
  [run]
  (str/join "\n" (cons (str "run " (:run-id run) ": "
                            (count (:results run)) " cases")
                       (map console-line (:results run)))))

(defn edn
  "The run map as EDN text."
  [run]
  (pr-str run))

(defn- esc
  [s]
  (-> (str s) (.replace "&" "&amp;") (.replace "<" "&lt;")
      (.replace ">" "&gt;")))

(defn junit
  "JUnit XML: one testsuite per run, one testcase per case, failure
   elements for failed steps."
  [run]
  (str "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
       "<testsuite name=\"" (esc (:run-id run)) "\" tests=\""
       (count (:results run)) "\">\n"
       (apply str
              (map (fn [r]
                     (str "  <testcase name=\"" (esc (:case r)) "\"\n"
                          (when (= :failed (:status r))
                            (str "    <failure message=\""
                                 (esc (some :error (:steps r))) "\"/>"))
                          "  </testcase>\n"))
                   (:results run)))
       "</testsuite>\n"))

(defn render
  "Dispatch on reporter keyword: :console :edn :junit."
  [reporter run]
  (case reporter
    :console (console run)
    :edn (edn run)
    :junit (junit run)
    (throw (ex-info (str "unknown reporter " reporter) {:reporter reporter}))))
