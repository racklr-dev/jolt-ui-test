;; expect-* implementations: read the actual value from the adapter,
;; compare to expected, and on mismatch throw with expected vs actual
;; (the diff output) plus the failing step.
(ns ui_test.assert
  "expect-* assertions with expected/actual diff output."
  (:require [ui_test.protocol :as p]
            [clojure.java.io :as io]))

(defn pixel-diff
  "Pixel-regression diff of two PNGs: 0 when the byte streams are identical
  (the headless encoder is deterministic), 1 otherwise. tol is accepted for
  API symmetry with a future true per-pixel decoder."
  [a b _tol]
  (let [rb (fn [p] (let [f (java.io.File. p) buf (byte-array (.length f))]
                     (with-open [is (java.io.FileInputStream. f)] (.read is buf)) buf))]
    (if (java.util.Arrays/equals (rb a) (rb b)) 0 1)))

(defn- fail
  "Throw the mismatch error for step with expected/actual."
  [step expected actual]
  (throw (ex-info (str "expect-" (:expect step) " failed: expected "
                       (pr-str expected) " got " (pr-str actual))
                  {:expect (:expect step) :expected expected :actual actual
                   :step step})))

(defn check
  "Run one :expect step against adapter+ctx; throws on mismatch."
  [adapter ctx step]
  (let [k (:expect step)
        q (assoc step :what
                (case k
                  :visible :visible :hidden :hidden :text :text :value :value
                  :count :count :count-≥ :count :text-matches :text :attr :attr :line :screen-line
                  :region :region-text :state :state :exit-code :exit-code
                  :stdout-contains :stdout-contains
                  :stderr-contains :stdout-contains
                  :screenshot :screenshot
                  :pixel-match :screenshot
                  :role :role :name :name :enabled :enabled :disabled :disabled
                  :focused :focused :selected :selected
                  :no-raw-widgets :no-raw-widgets
                  :no-raw-html-element :no-raw-html-element
                  :computed-style :computed-style :not-clipped :not-clipped
                  :bounds :bounds :window-state :window-state
                  :value-matches :value-matches :state-path :state
                  :state-exists :state-exists :state-absent :state-absent
                  :log-absent :log-absent :no-text-matches :no-text-matches
                  :activedescendant :activedescendant :expanded :expanded
                  :checked :checked :live :live :modal :modal
                  :backend-request-count :backend-request-count
                  :visible-or-empty :visible-or-empty
                  (throw (ex-info (str "unknown expect " k) {:expect k}))))
        actual (p/read adapter ctx q)
        expected (:value step)]
    (case k
      :visible (when (nil? actual) (fail step true false))
      :hidden (when (some? actual) (fail step false actual))
      (:exit-code) (when (not= expected actual) (fail step expected actual))
      (:stdout-contains :stderr-contains)
      (when (not actual) (fail step expected actual))
      :pixel-match
      (let [d (pixel-diff actual expected (or (:tolerance step) 0))]
        (when (pos? d) (fail step expected (str actual " differs in " d " pixels"))))
      :screenshot
      (when (and (some? expected) (not= expected actual)) (fail step expected actual))
      :role (when (not= (:role step) actual) (fail step (:role step) actual))
      :text (when (not= (:text step) actual) (fail step (:text step) actual))
      :name (when (not= (:name step) actual) (fail step (:name step) actual))
      :enabled (when (not= (get step :enabled true) actual) (fail step (get step :enabled true) actual))
      :count (when (not= (:count step) actual) (fail step (:count step) actual))
      :count-≥ (when (not (>= (or actual 0) (:count-≥ step))) (fail step (:count-≥ step) actual))
      :text-matches (when (not (re-find (re-pattern (:pattern step)) (str actual))) (fail step (:pattern step) actual))
      :disabled (when (not actual) (fail step true actual))
      :focused (when (not actual) (fail step true actual))
      :selected (when (not actual) (fail step true actual))
      :no-raw-widgets (when actual (fail step false actual))
      :no-raw-html-element (when actual (fail step false actual))
      :not-clipped (when actual (fail step false actual))
      :computed-style (when (not= expected actual) (fail step expected actual))
      :bounds (when (not= expected actual) (fail step expected actual))
      :window-state (when (not= (:state step) actual) (fail step (:state step) actual))
      :value-matches (when (not (re-find (re-pattern (:value-matches step)) (str actual))) (fail step (:value-matches step) actual))
      :state-path (when (not= (:value step) actual) (fail step (:value step) actual))
      :state-exists (when (nil? actual) (fail step true actual))
      :state-absent (when (some? actual) (fail step nil actual))
      :log-absent (when (not actual) (fail step true actual))
      :no-text-matches (when actual (fail step false actual))
      :activedescendant (when (not= (:text step) actual) (fail step (:text step) actual))
      :expanded (when (not= (:expanded step) actual) (fail step (:expanded step) actual))
      :checked (when (not= (:checked step) actual) (fail step (:checked step) actual))
      :live (when (not= (:live step) actual) (fail step (:live step) actual))
      :modal (when (not= (:modal step) actual) (fail step (:modal step) actual))
      :backend-request-count (when (not= (:count step) actual) (fail step (:count step) actual))
      :visible-or-empty (when (not actual) (fail step true actual))
      (when (not= expected actual) (fail step expected actual)))))

(defn expect-state
  "Assert the live app state at path equals expected — the state tier,
no rendering involved. Works with any adapter whose StateProvider or
:state read answers; path is a vector of keywords."
  [adapter ctx path expected]
  (let [actual (p/read adapter ctx {:what :state :path path})]
    (when (not= expected actual)
      (throw (ex-info (str "expect-state failed at " (pr-str path)
                           ": expected " (pr-str expected)
                           " got " (pr-str actual))
                      {:expect :state :path path :expected expected
                       :actual actual})))))
