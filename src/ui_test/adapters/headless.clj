;; Headless glimmer-cui adapter: mounts a registered view fn in an offscreen
;; glimmer-cui window (no X, no pty) and drives it. :screenshot writes a PNG;
;; :press/:type feed input. This is the pixel-perfect capture path — the CUI
;; x11 backend draws to a window, so a pty sees no text, but headless renders
;; offscreen and we assert on the frame.
(ns ui_test.adapters.headless
  "Headless glimmer-cui adapter: offscreen mount + screenshot + input."
  (:require [ui_test.protocol :as p]
            [glimmer-cui.headless :as h]
            [jolt.hyperjay.ui :as hj-ui]
            [jolt.hyperjay.cui :as hj-cui]
            [jolt.hyperjay.surface-cui :as hj-scui]))

(defn resolve-view
  "Map a view keyword to a zero-arg view fn. Apps extend this."
  [k]
  (case k
    :hyperjay/bench hj-ui/bench
    (throw (ex-info (str "headless: unknown view " k) {:view k}))))

(defrecord Headless [state]
  p/SurfaceAdapter
  (surface-id [this] :headless)
  (capabilities [this]
    {:verbs #{:spawn :press :type :mouse-move :mouse-click :drag :scroll :screenshot}
     :selectors #{} :state? false :capture :screenshot :reads #{:pixel}})
  (start [this ctx]
    (let [s (h/open {:width (or (get-in ctx [:size 1]) 1080)
                     :height (or (get-in ctx [:size 0]) 680)
                     :theme :dark})]
      (when-let [v (:view ctx)]
        (when (= v :hyperjay/bench)
          (hj-cui/install!)
          (hj-scui/install!))
        (h/mount! s [(resolve-view v)]))
      (assoc ctx :ui s)))
  (stop [this ctx]
    (when-let [s (:ui ctx)] (try (h/close! s) (catch Throwable _ nil)))
    ctx)
  (perform [this ctx op]
    (let [s (:ui ctx)]
      (case (:verb op)
        :spawn nil
        :press (h/key! s (:key op))
        :type (h/type-text! s (:text op))
        :mouse-move (h/move! s [(:x op) (:y op)])
        :mouse-click (h/click! s {:x (:x op) :y (:y op) :w 1 :h 1})
        :drag (h/drag! s [(:x op) (:y op)] [(:x2 op) (:y2 op)])
        :scroll (h/scroll! s [(:x op) (:y op)] (:dy op))
        :screenshot (when-let [path (:path op)]
                      (h/step! s 6)
                      (h/screenshot! s path)
                      (swap! state assoc :shot path))
        (throw (ex-info (str "headless: unknown verb " (:verb op)) {:verb (:verb op)})))
      {:ok true}))
  (read [this ctx query]
    (case (:what query)
      :screenshot (when-let [path (or (:path query) (:value query))]
                    (h/step! (:ui ctx) 6)
                    (h/screenshot! (:ui ctx) path)
                    path)
      :pixel (h/pixel-at (:ui ctx) (:x query) (:y query))
      :stdout ""
      (throw (ex-info (str "headless: unknown read " (:what query)) {:what (:what query)})))))

(defn new-headless [] (->Headless (atom {})))
