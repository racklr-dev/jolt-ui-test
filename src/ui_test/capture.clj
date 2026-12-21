;; Capture mode (libpqq Qcr's missing half): wrap any SurfaceAdapter and
;; tee every perform to a manifest buffer, so a manual session becomes a
;; replayable EDN case. Pure wrapper; no app changes required.
(ns ui_test.capture
  "Recording SurfaceAdapter: log every perform into a buffer you can spit
  as a jolt-ui-test manifest."
  (:require [ui_test.protocol :as p]))

(defrecord Recording [inner buf]
  p/SurfaceAdapter
  (surface-id [_] (p/surface-id inner))
  (capabilities [_] (p/capabilities inner))
  (start [this ctx] (p/start inner ctx))
  (stop [this ctx] (p/stop inner ctx))
  (perform [_ ctx op]
    (swap! buf conj {:do (:verb op) :target (:target op) :text (:text op)})
    (p/perform inner ctx op))
  (read [_ ctx q] (p/read inner ctx q)))

(defn start-recording
  "Wrap adapter inner; returns {:adapter <Recording> :buf <atom of ops>}."
  [inner]
  (let [buf (atom [])]
    {:adapter (->Recording inner buf) :buf buf}))

(defn recorded-manifest
  "Build a one-case manifest map from a recording buffer, for spitting."
  [buf & [{:keys [name surface] :or {name "recorded" surface :headless}}]]
  {:cases [{:name name :surface surface :steps (vec @buf)}]})

(defn save!
  "Spit the recorded manifest to path as EDN."
  [buf path & [opts]]
  (spit path (pr-str (recorded-manifest buf opts)))
  path)
