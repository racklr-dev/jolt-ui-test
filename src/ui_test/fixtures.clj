;; Fixture layer: named setup/teardown pairs with a lifecycle wrapper.
;; Cases declare :fixtures [name*]; run-case-with-fixtures runs setups
;; in order, the case, then teardowns in reverse, always.
(ns ui_test.fixtures
  "Fixture registry + lifecycle.")

(defonce registry (atom {}))

(defn register!
  "Register {:setup fn :teardown fn} (either may be nil) under name."
  [name fixture]
  (when-not (:setup fixture)
    (throw (ex-info "fixture needs :setup" {:name name})))
  (swap! registry assoc name fixture)
  name)

(defn lookup [name]
  (when-let [f (get @registry name)]
    f))

(defn run-with-fixtures
  "Run thunk with fixtures' setups (in order) and teardowns (reverse)."
  [names thunk]
  (let [fs (map lookup names)
        _ (doseq [f fs] ((:setup f)))]
    (try
      (thunk)
      (finally
        (doseq [f (reverse fs)]
          (when-let [td (:teardown f)] (td)))))))
