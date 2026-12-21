(ns ui_test.harness
  "Persist run results to harness.db (one row per case in test_runs)."
  (:require [clojure.java.jdbc :as jdbc]))

(defn record-run! [db-path run]
  (jdbc/with-db-connection [db {:connection-uri (str \"jdbc:sqlite:\" db-path)}]
    (jdbc/with-db-transaction [t db]
      (doseq [r (:results run)]
        (jdbc/insert! t :test_runs
                      {:run_id (:run-id run) :case_name (:case r)
                       :surface (name (:surface r)) :status (name (:status r))
                       :duration_ms (apply + (map :duration-ms (:steps r)))
                       :error (some :error (:steps r)) :started_at (:started-at run)})))))
