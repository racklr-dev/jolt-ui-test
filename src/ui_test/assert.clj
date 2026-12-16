;; expect-* implementations: read the actual value from the adapter,
;; compare to expected, and on mismatch throw with expected vs actual
;; (the diff output) plus the failing step.
(ns ui_test.assert
  "expect-* assertions with expected/actual diff output."
  (:require [ui_test.protocol :as p]))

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
                  :visible :text :hidden :text :text :text :value :value
                  :count :count :attr :attr :line :screen-line
                  :region :region-text :state :state :exit-code :exit-code
                  :stdout-contains :stdout-contains
                  :stderr-contains :stdout-contains
                  :screenshot :screenshot
                  (throw (ex-info (str "unknown expect " k) {:expect k}))))
        actual (p/read adapter ctx q)
        expected (:value step)]
    (case k
      :visible (when (nil? actual) (fail step true false))
      :hidden (when (some? actual) (fail step false actual))
      (:exit-code) (when (not= expected actual) (fail step expected actual))
      (:stdout-contains :stderr-contains)
      (when (not actual) (fail step expected actual))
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
