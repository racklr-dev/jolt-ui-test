;; ui_test.adapters.bui.surface — SurfaceAdapter over the Playwright rpc driver:
;; verbs :goto :click :fill :type :press :screenshot; reads :text :visible
;; :count :value against {:sel :css|:test-id|:role :value ...} targets.
(ns ui_test.adapters.bui.surface
  (:require [ui_test.protocol :as p]
            [ui_test.adapters.bui.rpc :as rpc]))

(defrecord Bui [rpc]
  p/SurfaceAdapter
  (surface-id [this] :bui)
  (capabilities [this]
    {:verbs #{:goto :click :fill :type :press :screenshot}
     :selectors #{:css :test-id :role} :state? false :capture :screenshot})
  (start [this ctx]
    (assoc ctx :rpc (rpc/start (or (:argv ctx) ["node" "drivers/playwright_driver.js"]))))
  (stop [this ctx]
    (when-let [r (:rpc ctx)] (try (rpc/close r) (catch Throwable _ nil)))
    ctx)
  (perform [this ctx op]
    (case (:verb op)
      :goto (rpc/call (:rpc ctx) :goto {:url (:url op)})
      :click (rpc/call (:rpc ctx) :click {:target (:target op)})
      :fill (rpc/call (:rpc ctx) :fill {:target (:target op) :text (:text op)})
      :type (rpc/call (:rpc ctx) :type {:target (:target op) :text (:text op)})
      :press (rpc/call (:rpc ctx) :press {:target (:target op) :key (:key op)})
      :screenshot (rpc/call (:rpc ctx) :screenshot {:path (:path op)})
      (throw (ex-info (str "bui: unknown verb " (:verb op)) {:verb (:verb op)})))
    {:ok true})
  (read [this ctx query]
    (case (:what query)
      :text (rpc/call (:rpc ctx) :text {:target (:target query)})
      :visible (rpc/call (:rpc ctx) :visible {:target (:target query)})
      :count (rpc/call (:rpc ctx) :count {:target (:target query)})
      :value (rpc/call (:rpc ctx) :value {:target (:target query)})
      :screenshot (rpc/call (:rpc ctx) :screenshot {})
      (throw (ex-info (str "bui: unknown read " (:what query)) {:what (:what query)})))))

(defn new-bui
  "Fresh bui adapter; argv defaults to node + drivers/playwright_driver.js."
  ([] (Bui. nil))
  ([argv] (Bui. nil)))
