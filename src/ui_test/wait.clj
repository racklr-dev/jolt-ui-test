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

(defn wait-until-state
  "Poll state at path until it equals expected, or timeout. When ctx has
:a revision-fn, re-read only when the revision changes (libpqq's pull
model: no fixed-interval sleep, no glitch)."
  [ctx path expected & [step]]
  (let [timeout-ms (or (:timeout-ms step) 5000) interval-ms (or (:interval-ms step) 50)
        t0 (System/currentTimeMillis) state-fn (:state-fn ctx) rev-fn (:revision-fn ctx)]
    (when-not state-fn (throw (ex-info "wait-until-state: ctx has no :state-fn" {:path path})))
    (loop [last-rev (when rev-fn (rev-fn))]
      (let [v (state-fn path)]
        (cond (= expected v) :passed
              (> (- (System/currentTimeMillis) t0) timeout-ms)
              (throw (ex-info (str "wait-until-state timed out at " (pr-str path)) {:path path :expected expected :actual v}))
              :else
              (do
                (when rev-fn
                  (let [r (rev-fn)]
                    (when (= r last-rev) (Thread/sleep interval-ms))))
                (when-not rev-fn (Thread/sleep interval-ms))
                (recur (when rev-fn (rev-fn)))))))))

(defn wait
  "Run one :wait step."
  [adapter ctx step]
  (case (:wait step)
    :wait-idle :passed
    :wait-for (wait-for (:predicate step) step)
    :wait-until (wait-until (:fn step) step)
    :wait-until-state (wait-until-state ctx (:path step) (:value step) step)
    (throw (ex-info (str "unknown wait " (:wait step)) {:wait (:wait step)}))))
