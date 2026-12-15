(ns unit.rpc-test
  (:require [ui_test.adapters.bui.rpc :as r]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

;; echo driver: answers every request line with {:id N :result "echo"}
(def driver
  ["sh" "-c"
   "while IFS= read -r l; do id=$(printf '%s' \"$l\" | sed 's/.*:id \\([0-9]*\\).*/\\1/'); printf '%s\\n' \"{:id $id :result \\\"echo\\\"}\"; done"])

(let [rpc (r/start driver)]
  (check "round-trip" "echo" (r/call rpc :echo {}))
  (check "round-trip2" "echo" (r/call rpc :echo {:a 1}))
  (check "close" 0 (r/close rpc)))

;; error path
(let [rpc (r/start ["sh" "-c"
                    "while IFS= read -r l; do id=$(printf '%s' \"$l\" | sed 's/.*:id \\([0-9]*\\).*/\\1/'); printf '%s\\n' \"{:id $id :error \\\"boom\\\"}\"; done"])]
  (check "error-throws" true
         (try (do (r/call rpc :x {}) false) (catch Exception _ true)))
  (r/close rpc))
(println "rpc ok")
