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
            [ui_test.protocol :as p]
            [ui_test.adapters.fake :as fake]
            [ui_test.adapters.cui :as cui]
            [ui_test.adapters.tui :as tui]
            [ui_test.adapters.headless :as headless]
            [ui_test.adapters.atspi.adapter :as atspi]
            [ui_test.adapters.cui_wasm.adapter :as cui-wasm]
            [ui_test.stream :as stream]
            [ui_test.adapters.bui.rpc :as rpc]))

(defrecord Bui [rpc]
  p/SurfaceAdapter
  (surface-id [this] :bui)
  (capabilities [this]
    {:verbs #{:goto :click :fill :type :press :screenshot}
     :selectors #{:css :test-id :role} :state? false :capture :screenshot})
  (start [this ctx]
    (assoc ctx :rpc (rpc/start ["node" "drivers/playwright_driver.js"])))
  (stop [this ctx]
    (when-let [r (:rpc ctx)] (try (rpc/close r) (catch Throwable _ nil)))
    ctx)
  (perform [this ctx op]
    (case (:verb op)
      :goto (rpc/call (:rpc ctx) :goto {:url (:url op)})
      :click (rpc/call (:rpc ctx) :click {:target (:target op)})
      :fill (rpc/call (:rpc ctx) :fill {:target (:target op) :text (:text op)})
      :type (rpc/call (:rpc ctx) :type {:target (:target op) :text (:text op)})
      :press (rpc/call (:rpc ctx) :press {:target (:target op) :key (:key op)})
      :screenshot (rpc/call (:rpc ctx) :screenshot {:path (:path op)})
      (throw (ex-info (str "bui: unknown verb " (:verb op)) {:verb (:verb op)})))
    {:ok true})
  (read [this ctx query]
    (case (:what query)
      :text (rpc/call (:rpc ctx) :text {:target (:target query)})
      :visible (rpc/call (:rpc ctx) :visible {:target (:target query)})
      :count (rpc/call (:rpc ctx) :count {:target (:target query)})
      :value (rpc/call (:rpc ctx) :value {:target (:target query)})
      (throw (ex-info (str "bui: unknown read " (:what query)) {:what (:what query)})))))

(def usage
  "Usage text for jolt -m ui_test.cli."
  (str "ui-test — unified GUI/TUI/CUI/BUI functional testing\n\n"
       "Usage: jolt -m ui_test.cli <command> [options]\n\n"
       "Commands:\n"
       "  run      Run cases from --manifest\n"
       "  list     List manifest case names\n"
       "  stream   Run an event-stream file (EDN/.jimg)\n\n"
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
          (:--register) (recur (drop 2 a) (assoc o :register v))
          (throw (ex-info (str "unknown flag " (first a)) {:flag (first a)}))))
      o)))

(defn- adapter-factory
  "Build the per-case adapter factory for an adapter keyword."
  [kw]
  (case kw
    :fake (fn [_] (fake/new-fake))
    :cui (fn [_] (cui/->Cui (atom {})))
    :headless (fn [_] (headless/new-headless))
    :atspi (fn [case] (atspi/new-atspi (:argv case)))
    :x11 (fn [case] (atspi/new-atspi (:argv case)))
    :cui-wasm (fn [case] (cui-wasm/new-cui-wasm (:argv case)))
    (throw (ex-info (str "adapter " kw " not wired yet") {:adapter kw}))))

(defn -main
  "CLI entry; returns exit code 0 on pass, 1 on any failed case."
  [& args]
  (let [[cmd & args] (vec args)]
    (cond
      (= cmd "stream")
      (let [f (first args)
            so (parse-opts (rest args))
            scfg (config/config (:profile so) (select-keys so [:artifacts-dir :reporter]))]
        (if (nil? f)
          (do (println "stream needs a file path\n" usage) 2)
          (let [run (stream/run-stream f (adapter-factory (:adapter so :headless)))]
            (println (report/render (:reporter scfg :console) run))
            (if (some #(= :failed (:status %)) (:results run)) 1 0))))
      :else
      (let [o (parse-opts args)
            cfg (config/config (:profile o) (select-keys o [:artifacts-dir :reporter]))]
        (cond
          (:help o) (println usage)
          (= cmd "list") (do (doseq [c (:cases (spec/prepare (:manifest o)))] (println (:name c))) 0)
          (nil? (:manifest o)) (do (println "run/list need --manifest\n" usage) 2)
          :else
          (do (when-let [r (:register o)] (require (symbol r)))
          (let [overrides (cond-> {}
                            (:surface o) (assoc :surface (:surface o))
                            (:filter o) (assoc :filter (:filter o)))
                manifest (spec/prepare (:manifest o) overrides)
                run (runner/run-manifest manifest (fn [case] ((adapter-factory (or (:adapter o) (:surface case) :fake)) case)))]
            (println (report/render (:reporter cfg :console) run))
            (if (some #(= :failed (:status %)) (:results run)) 1 0))))))))

(when *command-line-args*
  (System/exit (apply -main *command-line-args*)))
