;; Wait module: polling with timeout/interval config. :wait-for polls
;; a predicate fn until true or timeout; :wait-until polls a step fn
;; until it returns :passed; :wait-idle passes immediately (quiescence
;; is the adapter's job to assert). Config: {:timeout-ms :interval-ms}.
(ns ui_test.wait
  "Waits: polling, predicates, timeout/interval config.")

(def defaults
  "Default wait config: 5s timeout, 50ms interval."
  {:timeout-ms 5000 :interval-ms 50})

(defn- cfg
  "Merge step config over defaults."
  [step]
  (merge defaults (:wait-config step)))

(defn wait-for
  "Poll predicate until true or timeout; throws ex-info on timeout."
  [predicate & [step]]
  (let [{:keys [timeout-ms interval-ms]} (cfg step)
        t0 (System/currentTimeMillis)]
    (loop []
      (when (not (predicate))
        (when (> (- (System/currentTimeMillis) t0) timeout-ms)
          (throw (ex-info "wait-for timed out" {:timeout-ms timeout-ms})))
        (Thread/sleep interval-ms)
        (recur)))
    :passed))

(defn wait-until
  "Poll fn until it returns :passed or timeout; throws on timeout."
  [f & [step]]
  (wait-for (fn [] (= :passed (f))) step))

(defn wait
  "Run one :wait step: :wait-idle passes; :wait-for/:wait-until need
   :predicate/:fn in the step (set by adapters or tests)."
  [adapter ctx step]
  (case (:wait step)
    :wait-idle :passed
    :wait-for (wait-for (:predicate step) step)
    :wait-until (wait-until (:fn step) step)
    (throw (ex-info (str "unknown wait " (:wait step)) {:wait (:wait step)}))))
