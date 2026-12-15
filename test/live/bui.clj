;; Live BUI suite: the node driver starts, :goto loads a local page and
;; :click fires on it. Green in CI (playwright + chromium installed).
(ns live.bui
  (:require [ui_test.adapters.bui.rpc :as r]
            [clojure.java.io :as io]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(.mkdirs (io/file "target"))
(def html (io/file "target" "bui_page.html"))
(spit html "<!doctype html><title>bui</title><button data-test-id=\"go\" onclick=\"document.title='clicked'\">go</button>")

(def rpc (r/start ["node" "drivers/playwright_driver.js"]))
(check "goto" true (r/call rpc :goto {:url (str "file://" (.getAbsolutePath html))}))
(check "click" true (r/call rpc :click {:target {:sel :test-id :value "go"}}))
(check "close" 0 (r/close rpc))
(println "live bui OK")
