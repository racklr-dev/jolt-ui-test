(ns ui_test.cli
  "Command-line entry: jolt -m ui_test.cli run ...")

(def usage
  "Usage text for jolt -m ui_test.cli."
  (str "ui-test — unified GUI/TUI/CUI/BUI functional testing\n\n"
       "Usage: jolt -m ui_test.cli <command> [options]\n\n"
       "Commands:\n"
       "  run      Run cases from --manifest or discovered deftests\n"
       "  list     List discovered cases\n\n"
       "Options:\n"
       "  --surface S     Restrict to surface :cui :tui :gui :bui\n"
       "  --adapter A     Adapter keyword override\n"
       "  --filter RE     Case-name filter regex\n"
       "  --manifest F    EDN manifest path\n"
       "  --tags T        Comma-separated tag filter\n"
       "  --artifacts D   Artifact directory (default artifacts/)\n"
       "  --reporter R    console | edn | junit\n"
       "  --help          Show this help"))

(defn -main
  "CLI entry point; --help prints usage and exits 0."
  [& args]
  (let [a (vec args)]
    (cond
      (or (= a ["--help"]) (= a ["-h"]) (empty? a)) (println usage)
      (= (first a) "run") (println "run: not implemented yet (T6.3)")
      (= (first a) "list") (println "list: not implemented yet (T6.3)")
      :else (do (println (str "unknown command: " (first a) "\n" usage))
                (System/exit 2)))))

(when *command-line-args*
  (apply -main *command-line-args*))
