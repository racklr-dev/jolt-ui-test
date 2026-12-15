;; Qt adapter: Qt widgets carry an objectName, which AT-SPI surfaces as the
;; accessible name/id. Selector strategy, highest priority first:
;; :object-name, then :name, then :role-name (:tag). The adapter drives the
;; tree through the AT-SPI bindings in atspi.clj.
(ns ui_test.adapters.gui.qt
  "Qt GUI adapter: object-name priority strategy over the Qt widget tree."
  (:require [ui_test.protocol :as p]
            [ui_test.adapters.gui.atspi :as a]))

(def strategy
  "Selector kinds in resolution order for Qt surfaces."
  [:object-name :name :tag])

(defn- pred-for [sel]
  (case (:sel sel)
    :object-name #(= (:value sel) (a/acc-name %))
    :name        #(= (:value sel) (a/acc-name %))
    :tag         #(= (:value sel) (a/role-name %))))

(defn resolve-widget
  "First accessible under acc matching sel under the Qt strategy."
  [acc sel]
  (a/find-by acc (pred-for sel)))

(defrecord Qt [state]
  p/SurfaceAdapter
  (surface-id [this] :gui)
  (capabilities [this]
    {:verbs #{:click :fill :type :press :screenshot}
     :selectors #{:object-name :name :tag :test-id}
     :state? false :capture :screenshot})
  (start [this ctx]
    (a/init!)
    (-> ctx (assoc :root (:root ctx (a/by-role-name (:desktop ctx) "frame")))))
  (stop [this ctx] ctx)
  (perform [this ctx op]
    (let [w (resolve-widget (:root ctx) (:target op))]
      (when (nil? w)
        (throw (ex-info (str "qt: no widget for " (:target op))
                        {:verb (:verb op) :target (:target op)})))
      (case (:verb op)
        :click (a/click! w)
        :press (a/click! w)
        (:fill :type) (a/click! w)
        :screenshot (swap! state assoc :shot nil)
        (throw (ex-info (str "qt: unknown verb " (:verb op)) {:verb (:verb op)})))
      {:ok true}))
  (read [this ctx query]
    (let [w (resolve-widget (:root ctx) (:target query))]
      (case (:what query)
        :text (a/text w)
        nil))))

(defn new-qt
  "Fresh Qt adapter."
  []
  (Qt. (atom {})))
