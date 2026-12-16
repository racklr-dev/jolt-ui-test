;; CLI: jolt -m ui_test.cli run|list [options]. Parses flags, loads a
;; manifest through spec/prepare (overrides from --surface/--filter),
;; runs it through runner/run-manifest with the fake adapter unless
;; --adapter names a real one, and renders via report/render.
(ns ui_test.cli
  "CLI: jolt -m ui_test.cli run|list. Parses flags, loads a manifest, runs it and renders a report."
  (:require [ui_test.spec :as spec]
            [ui_test.runner :as runner]
            [ui_test.report :as report]
            [ui_test.config :as config]
            [ui_test.adapters.fake :as fake]
            [ui_test.adapters.cui :as cui]
            [ui_test.adapters.headless :as headless]))

(def usage
  "Usage text for jolt -m ui_test.cli."
  (str "ui-test — unified GUI/TUI/CUI/BUI functional testing\n\n"
       "Usage: jolt -m ui_test.cli <command> [options]\n\n"
       "Commands:\n"
       "  run      Run cases from --manifest\n"
       "  list     List manifest case names\n\n"
       "Options:\n"
       "  --surface S     Restrict to surface :cui :tui :gui :bui\n"
       "  --adapter A     Adapter keyword (default :fake)\n"
       "  --filter RE     Case-name filter regex\n"
       "  --manifest F    EDN manifest path (required)\n"
       "  --tags T        Comma-separated tag filter\n"
       "  --artifacts D   Artifact directory (default artifacts/)\n"
       "  --reporter R    console | edn | junit\n"
       "  --profile P     Config profile (e.g. :ci)\n"
       "  --help          Show this help"))

(defn- kw
  "Colon-or-bare string to keyword."
  [s] (keyword (if (.startsWith s ":") (subs s 1) s)))

(defn- parse-opts
  "Fold args into an opts map; throws on unknown flag."
  [args]
  (loop [a args o {}]
    (if (seq a)
      (let [k (keyword (first a))
            v (second a)]
        (case k
          (:--help :-h) (recur (rest a) (assoc o :help true))
          (:--surface) (recur (drop 2 a) (assoc o :surface (kw v)))
          (:--adapter) (recur (drop 2 a) (assoc o :adapter (kw v)))
          (:--filter) (recur (drop 2 a) (assoc o :filter v))
          (:--manifest) (recur (drop 2 a) (assoc o :manifest v))
          (:--tags) (recur (drop 2 a) (assoc o :tags v))
          (:--artifacts) (recur (drop 2 a) (assoc o :artifacts-dir v))
          (:--reporter) (recur (drop 2 a) (assoc o :reporter (kw v)))
          (:--profile) (recur (drop 2 a) (assoc o :profile (kw v)))
          (throw (ex-info (str "unknown flag " (first a)) {:flag (first a)}))))
      o)))

(defn- adapter-factory
  "Build the per-case adapter factory for an adapter keyword."
  [kw]
  (case kw
    :fake (fn [_] (fake/new-fake))
    :cui (fn [_] (cui/->Cui (atom {})))
    :headless (fn [_] (headless/new-headless))
    (throw (ex-info (str "adapter " kw " not wired yet") {:adapter kw}))))

(defn -main
  "CLI entry; returns exit code 0 on pass, 1 on any failed case."
  [& args]
  (let [[cmd & args] (vec args)
        o (parse-opts args)
        cfg (config/config (:profile o) (select-keys o [:artifacts-dir :reporter]))]
    (cond
      (:help o) (println usage)
      (= cmd "list") (do (doseq [c (:cases (spec/prepare (:manifest o)))] (println (:name c))) 0)
      (nil? (:manifest o)) (do (println "run/list need --manifest\n" usage) 2)
      :else
      (let [overrides (cond-> {}
                        (:surface o) (assoc :surface (:surface o))
                        (:filter o) (assoc :filter (:filter o)))
            manifest (spec/prepare (:manifest o) overrides)
            run (runner/run-manifest manifest (adapter-factory (:adapter o :fake)))]
        (println (report/render (:reporter cfg :console) run))
        (if (some #(= :failed (:status %)) (:results run)) 1 0)))))

(when *command-line-args*
  (System/exit (apply -main *command-line-args*)))
