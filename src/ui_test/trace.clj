;; Trace layer: per-run operation log, capture policy, artifacts.
;; Policy :always|:on-fail|:never decides when step captures (stdout
;; dumps, screenshots) are written under the artifacts dir.
(ns ui_test.trace
  "Op log + capture policy + artifacts.")

(defn artifacts-dir
  "Create and return the artifacts dir for a run-id."
  [run-id dir]
  (let [d (java.io.File. dir (str run-id))]
    (.mkdirs d)
    d))

(defn log-op
  "Append one op line to the run's op-log file; returns the line."
  [dir run-id op]
  (let [d (artifacts-dir run-id dir)
        line (str (System/currentTimeMillis) " " (pr-str op) "\n")]
    (spit (java.io.File. d "op-log.edn") line :append true)
    line))

(defn capture?
  "True when policy says capture this step's artifacts."
  [policy step-result]
  (case policy
    :always true
    :on-fail (= :failed (:status step-result))
    :never false
    (throw (ex-info (str "unknown capture policy " policy) {:policy policy}))))

(defn save-artifact
  "Write bytes/string under the run's artifacts dir; returns the path."
  [dir run-id name data]
  (let [d (artifacts-dir run-id dir)
        f (java.io.File. d name)]
    (spit f data)
    (.getAbsolutePath f)))
