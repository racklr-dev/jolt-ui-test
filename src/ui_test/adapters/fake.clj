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
                     (or (nil? (:test-id sel)) (= (:test-id sel) (:test-id e))))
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
           :url nil :state (or (:state ctx) {}))
    ctx)
  (stop [this ctx] ctx)
  (perform [this ctx op]
    (let [verb (:verb op) sel (:target op) els (:elements @state)]
      (case verb
        :goto (swap! state assoc :url (:url op))
        :click (when-let [e (find-el els sel)]
                 (swap! state update :clicked conj e))
        :fill (when-let [e (find-el els sel)]
                (swap! state update :elements
                       (fn [es] (mapv #(if (= e %) (assoc % :value (:value op)) %) es))))
        :type (swap! state update :stdout str (:text op))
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
        :state (get-in @state [:state (first (:path query))])
        :screenshot (do (spit (:path query) "\211PNG\r\n\032\n") {:shot (:path query)})
        :exit-code (:exit-code @state)
        :stdout-contains (boolean (re-find (re-pattern (:value query)) (:stdout @state)))
        (throw (ex-info (str "fake: unknown query " (:what query)) query))))))

(defn new-fake
  "Fresh fake adapter; ctx may seed :elements, :screen, :state."
  ([] (new-fake {}))
  ([ctx] (Fake. (atom {}))))
