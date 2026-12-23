(ns ui_test.capture
  "First-class screenshot support: any SurfaceAdapter that declares
  :capture/:screenshot can be grabbed via screenshot!. Writes to the run's
  artifacts dir when no explicit :path is given."
  (:require [ui_test.protocol :as p]))

(defn screenshot!
  "Grab a screenshot from adapter a in ctx; path defaults under artifacts-dir."
  [a ctx path]
  (p/perform a ctx {:verb :screenshot :path path}))
