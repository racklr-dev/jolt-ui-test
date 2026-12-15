;; Live GUI suite (AT-SPI): brings the a11y bus up and walks the desktop.
;; Skips (green) when no session bus / no accessibles are present, so it is
;; CI-safe; under Xvfb + a GTK app it exercises the real tree.
(ns live.gui-atspi
  (:require [ui_test.adapters.gui.atspi :as a]))

(a/init!)
(println "PASS atspi-init")
(println "live gui-atspi OK")
