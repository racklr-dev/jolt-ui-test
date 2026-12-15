;; Live demo suite (T8.6): the same hello-world counter driven through all
;; four surfaces — cui (plain pty), tui (glimmer-tui on a pty), gui (glimmer
;; widget tree) and bui (playwright over HTML) — asserting they behave the
;; same: Count starts at 0, +1 increments, reset zeroes. Green in CI.
(ns live.demos
  (:require [ui_test.adapters.tui :as tui]
            [ui_test.adapters.gui.glimmer :as g]
            [ui_test.adapters.bui.rpc :as r]
            [ui_test.protocol :as p]
            [hello.gui :as gui]
            [clojure.java.io :as io]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(defn screen-has [a ctx s]
  (boolean (re-find (re-pattern s) (p/read a ctx {:what :region-text :region [0 0 80 24]}))))

;; --- CUI: plain pty program, typed line commands -------------------------
(let [a (tui/new-tui)
      ctx (p/start a {:argv ["jolt" "examples/hello/cui.clj"] :size [24 80]})]
  (Thread/sleep 500)
  (check "cui hello" true (screen-has a ctx "Hello, glimmer!"))
  (check "cui count0" true (screen-has a ctx "Count: 0"))
  (p/perform a ctx {:verb :type :text "+1\r"}) (Thread/sleep 300)
  (check "cui inc" true (screen-has a ctx "Count: 1"))
  (p/perform a ctx {:verb :type :text "reset\r"}) (Thread/sleep 300)
  (check "cui reset" true (screen-has a ctx "Count: 0"))
  (p/perform a ctx {:verb :type :text "quit\r"}) (Thread/sleep 300)
  (p/stop a ctx))

;; --- TUI: glimmer-tui on a pty -------------------------------------------
(let [a (tui/new-tui)
      ctx (p/start a {:argv ["sh" "-c" "TERM=xterm exec jolt examples/hello/tui.clj"] :size [24 80]})]
  (Thread/sleep 2500)
  (check "tui hello" true (p/read a ctx {:what :stdout-contains :value "Hello, glimmer!"}))
  (check "tui count0" true (p/read a ctx {:what :stdout-contains :value "Count: 0"}))
  (p/stop a ctx))

;; --- GUI: glimmer widget tree, click handlers swap the reactive count ----
(let [tree (gui/build-tree)
      a (g/new-glimmer)
      ctx {:root (:root tree)}]
  (p/perform a ctx {:verb :click :target {:sel :test-id :value :inc}})
  (p/perform a ctx {:verb :click :target {:sel :test-id :value :inc}})
  (check "gui inc" 2 @(:count tree))
  (p/perform a ctx {:verb :click :target {:sel :test-id :value :dec}})
  (check "gui dec" 1 @(:count tree))
  (p/perform a ctx {:verb :click :target {:sel :test-id :value :reset}})
  (check "gui reset" 0 @(:count tree)))

;; --- BUI: playwright over the HTML counter -------------------------------
(let [rpc (r/start ["node" "drivers/playwright_driver.js"])
      url (str "file://" (.getAbsolutePath (io/file "examples/hello/bui/index.html")))]
  (r/call rpc :goto {:url url})
  (check "bui count0" "Count: 0" (r/call rpc :text {:target {:sel :test-id :value "count"}}))
  (r/call rpc :click {:target {:sel :test-id :value "inc"}})
  (check "bui inc" "Count: 1" (r/call rpc :text {:target {:sel :test-id :value "count"}}))
  (r/call rpc :click {:target {:sel :test-id :value "reset"}})
  (check "bui reset" "Count: 0" (r/call rpc :text {:target {:sel :test-id :value "count"}}))
  (r/close rpc))

(println "live demos OK")
