;; Spec layer: EDN manifest loader + schema validation. A manifest is
;; {:cases [case*] :overrides {...}}; cases are validated through
;; plan/normalize-case so manifest and DSL cases are identical data.
;; :overrides {:skip [case-name*] :timeout-ms n :surface kw} filters and
;; tunes a run without editing the manifest (T5.3).
(ns ui_test.spec
  "Manifest loading, schema validation, overrides."
  (:require [clojure.edn :as edn]
            [ui_test.plan :as plan]))

(defn- validate-manifest-shape
  "Throw unless m is {:cases [case*]} with named, steppable cases."
  [m]
  (when-not (map? m)
    (throw (ex-info "manifest is not a map" {:manifest m})))
  (when-not (vector? (:cases m))
    (throw (ex-info "manifest :cases must be a vector" {:manifest m})))
  (doseq [[i c] (map-indexed vector (:cases m))]
    (when-not (string? (:name c))
      (throw (ex-info (str "case " i " has no string :name") {:case c})))
    (when-not (vector? (:steps c))
      (throw (ex-info (str "case " (:name c) " has no :steps vector")
                      {:case (:name c)})))
    (plan/normalize-case c))
  m)

(defn load-manifest
  "Read an EDN manifest file, validate shape + cases; returns the map."
  [path]
  (let [m (edn/read-string (slurp path))]
    (validate-manifest-shape m)
    m))

(defn apply-overrides
  "Apply {:skip [names] :surface kw :timeout-ms n}: drop skipped cases,
   keep only :surface when given, stamp :timeout-ms onto kept cases."
  [manifest overrides]
  (let [skip (set (:skip overrides))
        surf (:surface overrides)
        tms (:timeout-ms overrides)]
    (assoc manifest :cases
           (vec (keep (fn [c]
                        (when-not (skip (:name c))
                          (when (or (nil? surf) (= surf (:surface c)))
                            (cond-> c tms (assoc :timeout-ms tms)))))
                      (:cases manifest))))))

(defn prepare
  "load-manifest + apply-overrides in one call; the runner takes this."
  ([path] (prepare path {}))
  ([path overrides]
   (apply-overrides (load-manifest path) overrides)))
