;; GUI adapter for glimmer apps: walks the backend's widget tree (nodes are
;; atoms holding {:id :tag :props :children :state}) and answers click/fill/
;; read by selector. The tree comes from ctx :root (a widget atom) or :tree
;; (a thunk), so tests can drive a headless tree without a window system.
(ns ui_test.adapters.gui.glimmer
  "Glimmer GUI adapter: widget-tree traversal, click/fill and text/value/count reads."
  (:require [ui_test.protocol :as p]))

(defn- kids [w] (:children @w))

(defn walk
  "Depth-first sequence of every widget under root (inclusive)."
  [root]
  (when root
    (let [w (deref root)]
      (mapcat (fn [c] (cons c (walk c))) (:children w)))))

(defn find-widget
  "First widget under root satisfying pred, or nil."
  [root pred]
  (some (fn [w] (if (pred @w) w (find-widget w pred)))
        (kids root)))

(defn- sel-pred [sel]
  (case (:sel sel)
    :test-id #(= (:test-id (:props %)) (:value sel))
    :name     #(= (:name (:props %)) (:value sel))
    :text     #(= (:text (:props %)) (:value sel))
    :tag      #(= (:tag %) (:value sel))))

(defn select
  "Widget atom matching sel {:sel :test-id|:name|:text|:tag :value ...}."
  [root sel]
  (find-widget root (sel-pred sel)))

(defn text-of
  "Visible text of a widget: its :text prop or concatenation of leaf texts."
  [w]
  (let [p @w]
    (or (:text (:props p))
        (when-let [cs (:children p)]
          (when (seq cs) (apply str (map text-of cs)))))))

(defrecord Glimmer [state]
  p/SurfaceAdapter
  (surface-id [this] :gui)
  (capabilities [this]
    {:verbs #{:click :fill :type :press :screenshot}
     :selectors #{:test-id :name :text :tag :index}
     :state? true :capture :screen})
  (start [this ctx]
    (let [root (or (:root ctx) (:tree ctx))]
      (-> ctx (assoc :root root))))
  (stop [this ctx] ctx)
  (perform [this ctx op]
    (let [root (:root ctx) w (select root (:target op))]
      (when (nil? w)
        (throw (ex-info (str "glimmer: no widget for " (:target op))
                        {:verb (:verb op) :target (:target op)})))
      (case (:verb op)
        :click (when-let [f (:on-click (:props @w))] (f) nil)
        :fill  (swap! w assoc-in [:props :value] (:text op))
        :type  (swap! w update-in [:props :value] str (:text op))
        :press (when-let [f (:on-press (:props @w))] (f (:key op)) nil)
        :screenshot (swap! state assoc :shot (mapv (fn [x] (deref x)) (cons root (walk root))))
        (throw (ex-info (str "glimmer: unknown verb " (:verb op)) {:verb (:verb op)})))
      {:ok true}))
  (read [this ctx query]
    (let [root (:root ctx)]
      (case (:what query)
        :text (text-of (select root (:target query)))
        :value (:value (:props @(select root (:target query))))
        :count (count (filter (fn [w] ((sel-pred (:target query)) @w)) (cons root (walk root))))
        :gl-area ((:gl-state ctx))
        :pixel ((:pixel-at ctx) (:at query))
        nil))))

(defn new-glimmer
  "Fresh glimmer adapter."
  []
  (Glimmer. (atom {})))
