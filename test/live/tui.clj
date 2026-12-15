;; Live TUI suite: drives a real process on a pty through the screen model
;; at a fixed 80x24 size, asserting line/region/cell reads off the grid.
;; Green in CI.
(ns live.tui
  (:require [ui_test.adapters.tui :as tui]
            [ui_test.protocol :as p]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(def a (tui/new-tui))
(def ctx (p/start a {:argv ["sh" "-c"
                            "printf 'HELLO'; read x; printf 'GOT-%s' \"$x\""]
                     :size [24 80]}))
(Thread/sleep 400)

;; grid is 80x24, first output lands on line 0
(check "size" [24 80] (p/read a ctx {:what :size}))
(check "line0" true (boolean (re-find #"HELLO" (p/read a ctx {:what :screen-line :line 0}))))
(check "cell" \H (p/read a ctx {:what :cell :row 0 :col 0}))

;; typed input is echoed by the pty line discipline and read by the program
(p/perform a ctx {:verb :type :text "world\r"})
(Thread/sleep 400)
(check "region" true
       (boolean (re-find #"GOT-world"
                         (p/read a ctx {:what :region-text :region [0 0 80 24]}))))

(p/perform a ctx {:verb :send-eof})
(Thread/sleep 400)
(check "exit" 0 (p/read a ctx {:what :exit-code}))
(p/stop a ctx)
(println "live tui OK")
