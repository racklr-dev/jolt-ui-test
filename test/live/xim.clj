;; Live XIM suite: the CUI X11 app (test/xim/test_x11_xim.c) with a text field,
;; and jolt-xim (a real XIM server) committing a fixed string when the field's
;; input context gains focus. Green proves CUI's X11 XIM client path delivers
;; composed text into the UI. Run by scripts/live-matrix.sh as suite "xim".
;;
;; Uses jolt's process/shell to orchestrate Xvfb + jolt-xim + the app; the app
;; binary is compiled here against CUI's built static lib. JOLT_XIM / CUI_BUILD
;; / X11_INC / X11_LIB override the located paths.
(ns live.xim
  (:require [clojure.java.shell :as sh]
            [clojure.java.io :as io]
            [ui_test.xvfb :as xvfb]))

(defn check [label ok]
  (when-not ok
    (println "FAIL" label)
    (System/exit 1))
  (println "PASS" label))

(defn- first-existing [cands]
  (some #(when (.exists (io/file %)) %) cands))

(def x11-inc (or (System/getenv "X11_INC")
                 (first-existing ["/nix/store/lqh9mgqk0ap2i6a06vlayckz8lx147fm-libx11-1.8.13-dev/include"])))
(def xorg-inc (or (System/getenv "XORG_INC")
                  (first-existing ["/nix/store/0hzdj9d1amf1ydaqpq8yax3fl02gig8r-xorgproto-2025.1/include"])))
(def x11-lib (or (System/getenv "X11_LIB")
                 "/nix/store/d6ygipmny4pw7h61b255yafbnvqjbmnx-libx11-1.8.14/lib"))
(def cui-build (or (System/getenv "CUI_BUILD") "/home/jm/projects/jolt/CUI/build"))
(def cui-inc (or (System/getenv "CUI_INC") "/home/jm/projects/jolt/CUI/include"))
(def jolt-xim (or (System/getenv "JOLT_XIM") "/home/jm/projects/jolt/jolt-xim/target/debug/jolt-xim"))
(def app-src "test/xim/test_x11_xim.c")
(def app-bin "target/xim_app")

(.mkdirs (io/file "target"))
(check "x11 headers" x11-inc)
(check "jolt-xim present" (.exists (io/file jolt-xim)))

;; compile the CUI X11 app against CUI's static lib
(let [cc (sh/sh "cc" app-src "-o" app-bin
                (str "-I" x11-inc) (str "-I" xorg-inc) (str "-I" cui-inc)
                (str cui-build "/libcui.a")
                (str "-L" x11-lib) "-lX11" "-lm")]
  (check "compile app" (zero? (:exit cc))))

;; run it under Xvfb; the app forks jolt-xim itself and checks the buffer
(xvfb/with-xvfb 320 240
  (fn [disp]
    (let [r (sh/with-sh-dir "."
              (sh/sh "env" (str "DISPLAY=" disp) (str "JOLT_XIM=" jolt-xim) app-bin))]
      (print (:out r))
      (check "app exit 0" (zero? (:exit r)))
      (check "no fail line" (not (re-find #"(?m)^fail" (:out r)))))))
(println "live xim OK")
