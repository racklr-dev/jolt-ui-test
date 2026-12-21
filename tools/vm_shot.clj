(ns vm-shot
  (:require [glimmer-cui.headless :as h]
            [jolt.hyperjay.cui :as c]
            [jolt.hyperjay.surface-cui :as sc]
            [jolt.hyperjay.ui :as b]
            [jolt.hyperjay.vm :as v]))

(defn -main [path]
  (c/install!)
  (sc/install!)
  (let [id (v/start! :desktop-x11)]
    (reset! v/focus id)
    (Thread/sleep 30000)
    (let [s (h/open {:width 1080 :height 680 :theme :dark})]
      (h/mount! s [b/bench])
      (h/frame! s)
      (h/screenshot! s path)
      (prn :ok))))
