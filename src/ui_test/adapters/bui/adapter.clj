;; ui_test.adapters.bui.adapter
(ns ui_test.adapters.bui.adapter
  "BUI SurfaceAdapter: drives a browser page through the node Playwright
   rpc driver. Implements the protocol so a manifest can run through
   runner/run-manifest against a real browser. Targets are flat selector
   maps ({:test-id \"go\"} | {:css \"...\"} | {:role \"button\"}); the driver
   accepts both that and the legacy {:sel :value} form."
  (:require [ui_test.protocol :as p]
            [ui_test.adapters.bui.rpc :as rpc]))

(defrecord BuI [argv]
  p/SurfaceAdapter
  (surface-id [this] :bui)
  (capabilities [this]
    {:verbs #{:goto :click :fill :type :press :screenshot}
     :selectors #{:css :test-id :role}
     :state? false :capture true :screenshot true})
  (start [this ctx] (assoc ctx :rpc (rpc/start (:argv this))))
  (stop [_ ctx] (when-let [r (:rpc ctx)] (rpc/close r)) ctx)
  (perform [this ctx op]
    (let [r (:rpc ctx) verb (:verb op)]
      (case verb
        :goto (rpc/call r :goto {:url (:url op)})
        :click (rpc/call r :click {:target (:target op)})
        :fill (rpc/call r :fill {:target (:target op) :text (or (:text op) (:value op))})
        :type (rpc/call r :type {:target (:target op) :text (:text op)})
        :press (rpc/call r :press {:target (:target op) :key (:key op)})
        :screenshot (rpc/call r :screenshot {:path (:path op)})
        (throw (ex-info (str "bui: unknown verb " verb) {:verb verb})))
      {:ok true}))
  (read [this ctx q]
    (let [r (:rpc ctx)]
      (case (:what q)
        :text (rpc/call r :text {:target (:target q)})
        :value (rpc/call r :value {:target (:target q)})
        :count (rpc/call r :count {:target (:target q)})
        :visible (rpc/call r :visible {:target (:target q)})
        :attr (rpc/call r :attr {:target (:target q) :name (:attr q)})
        (throw (ex-info (str "bui: unknown query " (:what q)) q))))))

(defn new-bui
  "Fresh BUI adapter; argv defaults to the node playwright driver."
  ([] (new-bui ["node" "drivers/playwright_driver.js"]))
  ([argv] (->BuI argv)))
