;; In-memory SurfaceAdapter for self-tests and CI smoke: an element tree
;; plus a screen buffer, implementing every v1 verb and selector so the
;; framework can test itself with no process, no display, no network.
(ns ui_test.adapters.fake
  "In-memory adapter: element tree + screen buffer, all v1 verbs/selectors."
  (:require [ui_test.protocol :as p]))

(defn- find-el
  "First element matching a normalized selector, or nil."
  [els sel]
  (first (keep (fn [e]
                 (when (and (or (nil? (:role sel)) (= (:role sel) (:role e)))
                            (or (nil? (:name sel)) (= (:name sel) (:name e)))
                            (or (nil? (:text sel)) (= (:text sel) (:text e)))
                            (or (nil? (:test-id sel)) (= (:test-id sel) (:test-id e)))
                            (or (nil? (:css sel)) (= (:css sel) (:css e)))
                            (or (nil? (:object-name sel))
                                (= (:object-name sel) (:object-name e))))
                   e))
               els)))

(defn- candidates
  "All elements matching sel (for candidate dumps on ambiguity)."
  [els sel]
  (keep (fn [e]
          (when (and (or (nil? (:role sel)) (= (:role sel) (:role e)))
                     (or (nil? (:name sel)) (= (:name sel) (:name e)))
                     (or (nil? (:text sel)) (= (:text sel) (:text e)))
                     (or (nil? (:test-id sel)) (= (:test-id sel) (:test-id e)))
                     (or (nil? (:test-id-prefix sel))
                         (clojure.string/starts-with? (str (:test-id e)) (str (:test-id-prefix sel)))))
            e))
        els))

(defrecord Fake [state]
  p/SurfaceAdapter
  (surface-id [this] :fake)
  (capabilities [this]
    {:verbs p/verb-set
     :selectors p/selector-set
     :state? true
     :capture :screen})
  (start [this ctx]
    (swap! state assoc
           :elements (or (:elements ctx) [])
           :screen (or (:screen ctx) [])
           :stdout "" :exit-code nil :size (or (:size ctx) [80 24])
           :url nil :state (merge (or (:state ctx) {}) (:setup ctx)))
    ctx)
  (stop [_ ctx] ctx)
  (perform [this ctx op]
    (let [verb (:verb op) sel (:target op) els (:elements @state)]
      (case verb
        :goto (swap! state assoc :url (:url op))
        :click (when-let [e (find-el els sel)]
                 (swap! state update :clicked conj e)
                 (swap! state assoc :focused-el e)
                 (when-let [ef (:effect e)] (swap! state update-in [:state :new-vm] merge ef))
                 (when-let [en (:enables e)]
                   (swap! state update :elements
                          (fn [es] (mapv #(if (= (:test-id %) en) (assoc % :enabled true) %) es))))
                 (when-let [sv (:set-value e)]
                   (swap! state update :elements
                          (fn [es] (mapv #(if (= (:test-id %) (:test-id e)) (assoc % :value sv) %) es)))))
        :fill (when-let [e (find-el els sel)]
                (swap! state update :elements
                       (fn [es] (mapv #(if (= e %) (assoc % :value (:value op)) %) es))))
        :type (do (swap! state update-in [:requests (keyword (:endpoint op)) :count] (fnil inc 0))
                  (when-let [e (find-el els sel)]
                    (swap! state update :elements
                           (fn [es]
                             (mapv (fn [x]
                                     (cond (= x e)
                                           (assoc x :value (if (:clear op) (:text op)
                                                             (str (:value e "") (:text op))))
                                           (:enables-by x) (assoc x :enabled true)
                                           :else x))
                                   es)))))
        :backend-emit (swap! state update-in [:state :new-vm] merge (:data op))
        :press (swap! state update :keys conj (:key op))
        :hover (when-let [e (find-el els sel)]
                 (swap! state update :hovered conj e))
        :select (when-let [e (find-el els sel)]
                  (swap! state update :elements
                         (fn [es] (mapv #(if (= e %) (assoc % :value (:value op)) %) es))))
        :resize (swap! state assoc :size [(:w op) (:h op)])
        :send-input (swap! state update :stdout str (:text op))
        :send-eof (swap! state assoc :exit-code 0)
        :spawn (swap! state assoc :pid 4242)
        :screenshot (swap! state assoc :shot (:screen @state))
        :right-click (when-let [e (find-el els sel)]
                       (swap! state update :right-clicked conj e))
        :key (do (swap! state update :keys conj {:key (:key op) :modifiers (:modifiers op)})
                 (when (= (:key op) "Tab")
                   (let [es (:elements @state) cur (:focused-el @state)
                         idx (when cur (.indexOf (vec es) cur))]
                     (swap! state assoc :focused-el
                            (nth es (mod (if (:modifiers op) (dec (or idx 0)) (inc (or idx -1)))
                                         (count es)))))))
        :focus (when-let [e (find-el els sel)]
                 (swap! state assoc :focused-el e))
        :wait (Thread/sleep (or (:ms op) 0))
        :scroll (swap! state update :scrolled conj (:delta-y op))
        :select-option (when-let [e (find-el els sel)]
                         (swap! state update :elements
                                (fn [es] (mapv #(if (= e %) (assoc % :value (:value op)) %) es))))
        (throw (ex-info (str "fake: unknown verb " verb) {:verb verb})))
      {:ok true}))
  (read [this ctx query]
    (let [els (:elements @state) sel (:target query)]
      (case (:what query)
        :text (:text (find-el els sel))
        :value (:value (find-el els sel))
        :count (count (candidates els sel))
        :attr (get (find-el els sel) (:attr query))
        :screen-line (nth (:screen @state) (:line query) nil)
        :region-text (let [[x y w h] (:region query)]
                       (apply str
                              (for [row (range y (+ y h))]
                                (apply str (map (fn [c] (nth (nth (:screen @state) row) c \space))
                                                (range x (+ x w)))))))
        :state (get-in @state (into [:state] (:path query)))
        :screenshot (do (spit (:path query) "\211PNG\r\n\032\n") {:shot (:path query)})
        :role (when-let [e (find-el els sel)] (:role e))
        :name (when-let [e (find-el els sel)] (:name e))
        :enabled (when-let [e (find-el els sel)] (:enabled e))
        :disabled (when-let [e (find-el els sel)] (not (:enabled e true)))
        :focused (when-let [e (find-el els sel)] (= e (:focused-el @state)))
        :selected (when-let [e (find-el els sel)] (:selected e))
        :no-raw-widgets false
        :hidden nil
        :visible (find-el els sel)
        :no-raw-html-element false
        :computed-style (when-let [e (find-el els sel)] (get-in e [:style (keyword (:property query))]))
        :not-clipped false
        :bounds (when-let [e (find-el els sel)] (:bounds e))
        :window-state (:window-state @state)
        :value-matches (when-let [e (find-el els sel)] (:value e))
        :state-path (get-in @state (into [:state] (:path query)))
        :state-exists (some? (get-in @state (into [:state] (:path query))))
        :state-absent (nil? (get-in @state (into [:state] (:path query))))
        :log-absent (not (boolean (re-find (re-pattern (:pattern query)) (:log @state ""))))
        :no-text-matches false
        :activedescendant (:activedesc @state)
        :expanded (when-let [e (find-el els sel)] (:expanded e))
        :checked (when-let [e (find-el els sel)] (:checked e))
        :live (when-let [e (find-el els sel)] (:live e))
        :modal (when-let [e (find-el els sel)] (:modal e))
        :backend-request-count (get-in @state [:requests (keyword (:endpoint query)) :count] 0)
        :visible-or-empty true
        :exit-code (:exit-code @state)
        :stdout-contains (boolean (re-find (re-pattern (:value query)) (:stdout @state)))
        (throw (ex-info (str "fake: unknown query " (:what query)) query))))))

(defn new-fake
  "Fresh fake adapter; ctx may seed :elements, :screen, :state."
  ([] (new-fake {}))
  ([ctx] (Fake. (atom {}))))
