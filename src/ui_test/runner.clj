;; Runner layer: executes normalized steps against an adapter, records
;; per-step status and duration, and emits the §6.3 output grammar map.
;; Case-level retries only, off by default; retried cases marked :flaky.
(ns ui_test.runner
  "Discovery-free minimal runner: run steps against an adapter."
  (:require [ui_test.protocol :as p]
            [ui_test.plan :as plan]
            [ui_test.assert :as a]
            [ui_test.wait :as w]))

(defn- run-step
  "Run one step against adapter+ctx; returns the step result map with
:status :passed|:failed and :duration-ms."
  [adapter ctx step]
  (let [t0 (System/currentTimeMillis)
        result (try
                 (cond
                   (:do step)
                   (do (p/perform adapter ctx (assoc step :verb (:do step))) :passed)
                   (:expect step)
                   (do (a/check adapter ctx step) :passed)
                   (:wait step)
                   (do (w/wait adapter ctx step) :passed)
                   :else :skipped)
                 (catch Exception e
                   {:failed e}))
        ms (- (System/currentTimeMillis) t0)]
    (if (map? result)
      {:index nil :status :failed :duration-ms ms :error (ex-message (:failed result))}
      {:index nil :status result :duration-ms ms})))

(defn run-case
  "Run one normalized case against adapter; returns {:case :surface
:status :passed|:failed :steps [...]} per the output grammar."
  [case adapter]
  (let [ctx (p/start adapter {:argv (:argv case) :size (:size case) :view (:view case)})
        steps (mapv #(run-step adapter ctx %) (:steps case))
        status (if (some #(= :failed (:status %)) steps) :failed :passed)]
    (p/stop adapter ctx)
    {:case (:name case) :surface (:surface case) :status status
     :steps (map-indexed (fn [i s] (assoc s :index i)) steps)}))

(defn run-manifest
  "Run every case of a manifest map against a fresh adapter per case
(factory fn); returns the §6.3 run map."
  [manifest adapter-factory]
  {:run-id (str (System/nanoTime))
   :started-at (System/currentTimeMillis)
   :results (mapv (fn [case]
                    (let [ad (adapter-factory case)]
                      (plan/validate-plan case (p/capabilities ad))
                      (run-case case ad)))
                  (:cases manifest))})
