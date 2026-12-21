;; Event-stream format: a flat, replayable sequence of ops (the capture
;; buffer's shape) stored as EDN or .jimg. jolt-ui-test loads it and runs it
;; through the runner as a single case, so "use the app once" becomes a file
;; you can commit and replay. .jimg is just EDN with a different extension.
(ns ui_test.stream
  "Load and run flat event streams (EDN / .jimg)."
  (:require [ui_test.runner :as r]))

(defn load-stream
  "Read an event-stream file (EDN or .jimg). Accepts either a bare vector
of ops or a map {:surface :view :events [op*]}; returns a runner case map."
  [path]
  (let [d (read-string (slurp path))]
    (cond
      (vector? d) {:name (str "stream:" path) :surface :headless :view :headless :steps d}
      (and (map? d) (:events d))
      (-> d (assoc :name (or (:name d) (str "stream:" path)))
          (assoc :steps (:events d)) (dissoc :events))
      :else (throw (ex-info (str "not an event stream: " path) {:path path})))))

(defn run-stream
  "Load and run an event-stream file against adapter-factory with opts."
  [path adapter-factory & [opts]]
  (r/run-manifest {:cases [(load-stream path)]} adapter-factory opts))
