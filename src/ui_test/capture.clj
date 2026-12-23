(ns ui_test.capture
  "First-class screenshot support + recording helper."
  (:require [ui_test.protocol :as p]))

(defn screenshot!
  "Grab a screenshot from adapter a in ctx; path defaults under artifacts-dir."
  [a ctx path]
  (p/perform a ctx {:verb :screenshot :path path}))

(defn recorded-manifest
  "Build a one-case manifest whose :steps are the recorded ops."
  [ops-atom]
  {:cases [{:name "recorded" :steps @ops-atom}]})

(defn start-recording
  "Wrap adapter, returning {:adapter :buf} where :buf collects ops."
  [adapter]
  (let [buf (atom [])]
    {:buf buf
     :adapter (reify p/SurfaceAdapter
                (surface-id [_] (p/surface-id adapter))
                (capabilities [_] (p/capabilities adapter))
                (start [this ctx] (p/start adapter ctx))
                (stop [this ctx] (p/stop adapter ctx))
                (perform [this ctx op] (swap! buf conj op) (p/perform adapter ctx op))
                (read [this ctx q] (p/read adapter ctx q)))}))
