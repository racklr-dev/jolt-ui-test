;; Docstring audit: every public ns under src/ui_test must carry a docstring in
;; its ns form, so the library stays self-documenting. Fails listing any ns
;; whose header has no string literal before :require.
(ns unit.doc-test
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.java.io :as io]))

(defn- src-files
  "Every .clj under src/ui_test, recursively."
  []
  (let [root (io/file "src/ui_test")]
    (filter #(.isFile %)
            (file-seq root))))

(defn- docstring?
  "True when the ns form of `f` has a string docstring before :require."
  [f]
  (let [t (slurp f)
        i (.indexOf t "(ns ")
        j (.indexOf t ":require")
        head (subs t i (if (pos? j) j (count t)))]
    (boolean (re-find #"\"" (subs head 4)))))

(deftest every-ns-has-a-docstring
  (testing "no public ns lacks a docstring"
    (let [bad (filter (comp not docstring?) (src-files))]
      (is (empty? bad) (str "missing docstrings: " (map str bad))))))
