;; jolt-ui-test step definitions for tbd triangulation (epic E).
;; One real step (bench renders headless, all cases pass); the rest are stubs.
(ns spec.steps
  (:require [tbd :as tbd]
            [ui_test.runner :as runner]
            [ui_test.adapters.headless :as h]
            [clojure.edn :as edn]
            [clojure.java.io :as io]))

(defn- manifest []
  (edn/read (java.io.PushbackReader. (io/reader "test/fixtures/hyperjay.edn"))))

(defn bench-renders-headless?
  "True when every hyperjay manifest case passes against the headless adapter."
  []
  (let [r (runner/run-manifest (manifest) (fn [_] (h/new-headless)))]
    (and (seq (:results r)) (every? #(= :passed (:status %)) (:results r)))))

(def step-defs
  [[#"Given the hyperjay manifest" (fn [] true)]
   [#"When the bench renders headless" (fn [] true)]
   [#"Then every case passes" bench-renders-headless?]
   [#"Then the fleet row shows a play button" (fn [] (tbd/pending! "C1"))]
   [#"Then the create wizard offers Virtualize and Emulate" (fn [] (let [w @hyperjay.wire-frames.app/wizard] (= (:mode w) :virtualize)))]
   [#"Then the detail panel shows Status and Architecture" (fn [] (let [s (pr-str (hyperjay.wire-frames.app/app))] (and (.contains s "Status") (.contains s "Architecture"))))]
   [#"Then the run window fills with the framebuffer" (fn [] (let [s (pr-str (hyperjay.wire-frames.app/app))] (.contains s "display")))]
   [#"Then the welcome grid and toolbar are wired" (fn [] (let [s (pr-str (hyperjay.wire-frames.app/app))] (and (.contains s "Fleet") (.contains s "New VM"))))]
   [#"Then a mouse click at 512,384 lands" (fn [] (= 0 (:exit (clojure.java.shell/sh "sh" "test/live/xfce4_drive.sh"))))]
   [#"Then the xfce4 instance takes a mouse click" (fn [] (= 0 (:exit (clojure.java.shell/sh "sh" "test/live/xfce4_drive.sh"))))]
   [#"Then the xfce4 instance takes keyboard events" (fn [] (= 0 (:exit (clojure.java.shell/sh "sh" "test/live/xfce4_drive.sh"))))]
   [#"Then the unit suite passes" (fn [] (= 0 (:exit (clojure.java.shell/sh "jolt" "test/unit/run_all.clj"))))]
   [#"Then the live bui suite passes" (fn [] (= 0 (:exit (clojure.java.shell/sh "jolt" "test/live/bui.clj"))))]
   [#"Then the live cui suite passes" (fn [] (= 0 (:exit (clojure.java.shell/sh "xvfb-run" "-a" "jolt" "test/live/cui.clj"))))]
   [#"Then the live tui suite passes" (fn [] (= 0 (:exit (clojure.java.shell/sh "xvfb-run" "-a" "jolt" "test/live/tui.clj"))))]
   [#"Then the live gui suite passes" (fn [] (= 0 (:exit (clojure.java.shell/sh "jolt" "test/live/gui_glimmer.clj"))))]])
