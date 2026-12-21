;; ui_test.adapters.cui_wasm.adapter
(ns ui_test.adapters.cui_wasm.adapter
  "CUI WASM SurfaceAdapter: drives a browser page through the node Playwright
   driver, with window.__cui as the semantic fallback. Targets are selector
   maps or {:sem-id n} for direct semantic dispatch; :sem-tree reads the whole
   tree the page mirrors."
  (:require [ui_test.protocol :as p]
            [ui_test.adapters.bui.rpc :as rpc]))

(defrecord CuiWasm [argv]
  p/SurfaceAdapter
  (surface-id [this] :cui-wasm)
  (capabilities [this]
    {:verbs #{:goto :click :fill :type :press :screenshot}
     :selectors #{:css :test-id :role}
     :state? false :capture true :screenshot true})
  (start [this ctx] (assoc ctx :rpc (rpc/start (:argv this))))
  (stop [_ ctx] (when-let [r (:rpc ctx)] (rpc/close r)) ctx)
  (perform [this ctx op]
    (let [r (:rpc ctx) verb (:verb op) t (:target op)]
      (if (:sem-id t)
        (rpc/call r :sem {:id (:sem-id t) :action (case verb :click 0 :fill 3 :press 1 0)
                          :text (or (:text op) (:value op))})
        (case verb
          :goto (rpc/call r :goto {:url (:url op)})
          :click (rpc/call r :click {:target t})
          :fill (rpc/call r :fill {:target t :text (or (:text op) (:value op))})
          :type (rpc/call r :type {:target t :text (:text op)})
          :press (rpc/call r :press {:target t :key (:key op)})
          :screenshot (rpc/call r :screenshot {:path (:path op)})
          (throw (ex-info (str "cui-wasm: unknown verb " verb) {:verb verb}))))
      {:ok true}))
  (read [this ctx q]
    (let [r (:rpc ctx)]
      (case (:what q)
        :sem-tree (rpc/call r :sem-tree {})
        :text (rpc/call r :text {:target (:target q)})
        :value (rpc/call r :value {:target (:target q)})
        :count (rpc/call r :count {:target (:target q)})
        :visible (rpc/call r :visible {:target (:target q)})
        :attr (rpc/call r :attr {:target (:target q) :name (:attr q)})
        (throw (ex-info (str "cui-wasm: unknown query " (:what q)) q)))))
)

(defn new-cui-wasm
  "Fresh CUI WASM adapter; argv defaults to the node playwright driver."
  ([] (new-cui-wasm ["node" "drivers/playwright_driver.js"]))
  ([argv] (->CuiWasm (or argv ["node" "drivers/playwright_driver.js"]))))
