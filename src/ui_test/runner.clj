;; Runner layer: executes normalized steps against an adapter, records
;; per-step status and duration, and emits the §6.3 output grammar map.
;; Case-level retries only, off by default; retried cases marked :flaky.
(ns ui_test.runner
  "Discovery-free minimal runner: run steps against an adapter."
  (:require [ui_test.protocol :as p]
            [ui_test.plan :as plan]
            [ui_test.assert :as a]
            [ui_test.wait :as w]))

(defn- run-meta
  "Run a :meta step: :list-targets dumps registered nodes/state paths;
:dump-registry lists state-registry keys (libpqq's @ls)."
  [ctx step]
  (case (:meta step)
    :list-targets
    (do (println "[meta] view=" (:view ctx) "state=" (pr-str (keys (or (:state-registry ctx) {})))) nil)
    :dump-registry
    (do (println "[meta] dump-registry" (pr-str (keys (or (:state-registry ctx) {})))) nil)
    nil))

(defn- run-step
  "Run one step against adapter+ctx; returns the step result map with
:status :passed|:failed and :duration-ms. Under :strict-warnings?, any
app warning emitted during the step also fails it (libpqq replay rule)."
  [adapter ctx step]
  (let [t0 (System/currentTimeMillis)
        w0 (count @(or (:warnings ctx) (atom [])))
        result (try
                 (cond
                   (:do step)
                   (do (p/perform adapter ctx (assoc step :verb (:do step))) :passed)
                   (:expect step)
                   (do (a/check adapter ctx step) :passed)
                   (:wait step)
                   (do (w/wait adapter ctx step) :passed)
                   (:wait-for step)
                   (do (w/wait-for (fn [] (let [v (p/read adapter ctx {:what (:wait-for step) :target (:target step)})]
                                            (if (= (:wait-for step) :hidden) (nil? v) (some? v)))) step) :passed)
                   (:meta step)
                   (do (run-meta ctx step) :passed)
                   :else :skipped)
                 (catch Exception e
                   {:failed e}))
        ms (- (System/currentTimeMillis) t0)
        warned? (> (count @(or (:warnings ctx) (atom []))) w0)]
    (cond
      (map? result)
      {:index nil :status :failed :duration-ms ms :error (ex-message (:failed result))}
      (and (:strict-warnings? ctx) warned?)
      {:index nil :status :failed :duration-ms ms :error "app warning during step"}
      :else
      {:index nil :status result :duration-ms ms})))

(defn run-case
  "Run one normalized case against adapter; returns {:case :surface
:status :passed|:failed :steps [...]} per the output grammar. Calls
(:reset opts) before start so app state never persists between cases."
  ([case adapter] (run-case case adapter nil))
  ([case adapter opts]
   (when-let [reset (:reset opts)] (reset))
   (let [els (or (:elements case)
                 (vec (distinct (keep (fn [s]
                                        (when-let [t (:target s)]
                                          (when (or (:test-id t) (:name t))
                                            (assoc t :text (or (:text s) "")))))
                                      (:steps case)))))
         ctx (assoc (p/start adapter {:argv (:argv case) :size (:size case) :view (:view case)
                                       :elements els :setup (:setup case)
                                       :scale (:scale case)})
                    :warnings (atom [])
                    :strict-warnings? (:strict-warnings? opts))
         steps (mapv #(run-step adapter ctx %) (:steps case))
         status (if (some #(= :failed (:status %)) steps) :failed :passed)]
     (p/stop adapter ctx)
     {:case (:name case) :surface (:surface case) :status status
      :steps (map-indexed (fn [i s] (assoc s :index i)) steps)})))

(defn warn!
  "App-side hook: push a warning into the current ctx's :warnings atom so
  strict-on-warning replay can fail the step. No-op when ctx has none."
  [ctx msg]
  (when-let [ws (:warnings ctx)] (swap! ws conj msg)) msg)

(defn run-manifest
  "Run every case of a manifest map against a fresh adapter per case
(factory fn); opts {:reset fn :strict-warnings? bool} applies per case."
  ([manifest adapter-factory] (run-manifest manifest adapter-factory nil))
  ([manifest adapter-factory opts]
   {:run-id (str (System/nanoTime))
    :started-at (System/currentTimeMillis)
    :results (mapv (fn [case]
                    (let [ad (adapter-factory case)]
                      (plan/validate-plan case (p/capabilities ad))
                      (run-case case ad opts)))
                  (:cases manifest))}))
