;; Wait module: polling, predicates, selector waits (full version T5.5).
(ns ui_test.wait
  "Waits: minimal placeholder; polling/timeout config lands in T5.5.")

(defn wait
  "Run one :wait step against adapter+ctx. Placeholder: :wait-idle
passes immediately; others throw until T5.5."
  [adapter ctx step]
  (case (:wait step)
    :wait-idle :passed
    (throw (ex-info (str "wait " (:wait step) " not implemented until T5.5")
                    {:wait (:wait step)}))))
