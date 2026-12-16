;; validate_ui — tooling to validate the hyperjay bench against the UTM examples.
;; 1) glyph probe: which codepoints the CUI font actually renders.
;; 2) render the bench headless to a png.
;; 3) crop the sidebar region for side-by-side with the locked reference.
;;
;;   jolt tools/validate_ui.clj [out.png] [ref.png]
(ns validate-ui
  (:require [glimmer-cui.headless :as h]
            [jolt.hyperjay.cui :as cui]
            [jolt.hyperjay.surface-cui :as sc]
            [jolt.hyperjay.ui :as bench]
            [clojure.java.io :as io]))

(def reference
  "The locked UTM example the sidebar is matched against."
  "/home/jm/projects/jolt/hyperjay/spec/utm-ux-debian-install-example/Screenshot_2026-12-15_20-52-24.png")

(defn glyph-probe []
  (let [s (h/open {:width 400 :height 60})]
    (h/mount! s [:label {:label "A a 0 ▶ ● ■ ◆ ★ ▷ ✕ →"}])
    (h/frame! s)
    (h/screenshot! s "/tmp/glyph-probe.png")
    :probed))

(defn -main [& [out ref]]
  (cui/install!) (sc/install!)
  (glyph-probe)
  (let [s (h/open {:width 700 :height 500})]
    (h/mount! s (bench/bench))
    (h/frame! s)
    (h/screenshot! s (or out "/tmp/bench.png")))
  (prn :reference (or ref reference)))
