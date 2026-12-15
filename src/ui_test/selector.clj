;; Selector model: normalized maps, adapter-interpreted. Known keys come
;; from ui_test.protocol/selector-set; anything else is a validation error
;; carrying the exact key path. Ambiguous resolution fails with a candidate
;; dump, never a silent first-match.
(ns ui_test.selector
  "Selector normalization, validation, and candidate dumping."
  (:require [ui_test.protocol :as p]
            [clojure.string :as str]))

(def known-keys
  "Every legal selector key."
  p/selector-set)

(defn- check-one
  "Validate a single selector map; throws ex-info with {:path :key} on
unknown keys or malformed values."
  [sel path]
  (when-not (map? sel)
    (throw (ex-info (str "selector at " path " is not a map")
                    {:path path :got sel})))
  (doseq [[k v] sel]
    (when-not (known-keys k)
      (throw (ex-info (str "unknown selector key " k " at " path)
                      {:path (conj (vec path) k) :key k :known known-keys})))
    (case k
      (:role :index) nil
      (:name :text :css :test-id :object-name :contains)
      (when-not (string? v)
        (throw (ex-info (str "selector key " k " at " path " must be a string")
                        {:path (conj (vec path) k) :got v})))
      (:region)
      (when-not (and (vector? v) (= 4 (count v)) (every? int? v))
        (throw (ex-info (str ":region at " path " must be [x y w h] ints")
                        {:path path :got v})))
      (:cell)
      (when-not (and (vector? v) (= 2 (count v)) (every? int? v))
        (throw (ex-info (str ":cell at " path " must be [row col] ints")
                        {:path path :got v})))
      (:line)
      (when-not (int? v)
        (throw (ex-info (str ":line at " path " must be an int")
                        {:path path :got v})))
      (:path)
      (when-not (and (vector? v) (every? keyword? v))
        (throw (ex-info (str ":path at " path " must be a vector of keywords")
                        {:path path :got v})))
      nil))
  sel)

(defn normalize
  "Validate and return sel as a normalized selector map. Throws ex-info
with an exact :path on unknown keys or malformed values."
  ([sel] (normalize sel []))
  ([sel path] (check-one sel path)))

(defn normalize-many
  "Normalize a vector of selectors, each error path prefixed by index."
  [sels]
  (into [] (map-indexed (fn [i s] (normalize s [:selectors i])) sels)))

(defn candidate-dump
  "Format ambiguous-resolution candidates for a failure message: one
'index: key=value ...' line per candidate map."
  [candidates]
  (str "ambiguous selector, " (count candidates) " candidates:\n"
       (str/join "\n"
                 (map-indexed
                  (fn [i c]
                    (str "  [" i "] "
                         (str/join " " (map (fn [[k v]] (str k "=" v)) c))))
                  candidates))))
