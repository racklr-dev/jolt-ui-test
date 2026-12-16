;; Unit suite entry: runs every *_test in test/unit against the fake
;; adapter only. Green exit 0; any check failure exits 1.
(doseq [f ["protocol" "selector" "plan" "fake" "runner" "pty" "cui" "ansi" "screen" "tui" "glimmer" "rpc" "edge" "config" "wait" "report" "trace" "fixtures" "doc" "headless"]]
  (require (symbol (str "unit." f "-test"))))
(println "unit suite OK")
