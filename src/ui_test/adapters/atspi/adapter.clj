;; ui_test.adapters.atspi.adapter
(ns ui_test.adapters.atspi.adapter
  "AT-SPI SurfaceAdapter: drives a native CUI app through the out-of-process
   cui-atspi-adapter and pyatspi (drivers/atspi_driver.py). Targets are
   selector maps ({:role :button :name \"Next\"} | {:test-id \"save\"}); the
   driver finds the accessible and returns a handle the verbs use."
  (:require [ui_test.protocol :as p]
            [ui_test.adapters.bui.rpc :as rpc]))

(defrecord Atspi [argv]
  p/SurfaceAdapter
  (surface-id [this] :atspi)
  (capabilities [this]
    {:verbs #{:click :fill :press}
     :selectors #{:role :name :test-id}
     :state? false :capture false})
  (start [this ctx] (assoc ctx :rpc (rpc/start (:argv this))))
  (stop [_ ctx] (when-let [r (:rpc ctx)] (rpc/close r)) ctx)
  (perform [this ctx op]
        (let [r (:rpc ctx) verb (:verb op) t (:target op)
          f (rpc/call r :find {:role (:role t) :name (:name t) :test-id (:test-id t)})]
      (when-not (:found f)
        (throw (ex-info (str "atspi: no accessible for " t) {:verb verb :target t})))
      (case verb
        :click (do (rpc/call r :invoke {:handle (:handle f) :action 0}) (Thread/sleep 300))
        :fill (rpc/call r :invoke {:handle (:handle f) :action 3 :text (or (:text op) (:value op))})
        :press (rpc/call r :invoke {:handle (:handle f) :action 1})
        (throw (ex-info (str "atspi: unknown verb " verb) {:verb verb})))
      {:ok true}))
  (read [this ctx q]
    (let [r (:rpc ctx) t (:target q)]
      (if (= (:what q) :visible)
        {:visible (loop [n 0] (let [v (:visible (rpc/call r :visible {:target t}))] (if (or v (>= n 10)) v (do (Thread/sleep 100) (recur (inc n))))))}
        (let [f (rpc/call r :find {:role (:role t) :name (:name t) :test-id (:test-id t)})]
          (when-not (:found f)
            (throw (ex-info (str "atspi: no accessible for " t) q)))
          (case (:what q)
            :text (:text (rpc/call r :read {:handle (:handle f) :what :text}))
            :value (:value (rpc/call r :read {:handle (:handle f) :what :value}))
            :state (:state (rpc/call r :read {:handle (:handle f) :what :state}))
            (throw (ex-info (str "atspi: unknown query " (:what q)) q)))))))
)

(defn new-atspi
  "Fresh AT-SPI adapter; argv defaults to the pyatspi driver."
  ([] (new-atspi ["python3" "drivers/atspi_driver.py"]))
  ([argv] (->Atspi (or argv ["python3" "drivers/atspi_driver.py"]))))
