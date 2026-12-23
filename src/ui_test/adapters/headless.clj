(ns ui_test.adapters.headless
  "Headless glimmer-cui adapter: offscreen mount + screenshot + input, plus
  selector-driven :click/:fill verbs and :text/:visible/:count/:value/:attr reads."
  (:require [ui_test.protocol :as p]
            [glimmer-cui.headless :as h]))

(def view-registry (atom {}))
(defn register-view! [k f] (swap! view-registry assoc k f) nil)
(def state-registry (atom {}))
(defn register-state! [k f] (swap! state-registry assoc k f) nil)
(defn- resolve-state [k] (or (@state-registry k) (throw (ex-info (str "headless: no state for " k) {:view k}))))

(defn- try-autoregister [k]
  (when (= "hyperjay" (namespace k)) (try (require 'hyperjay-ui-test) (catch Throwable _ nil))))

(defn resolve-view [k]
  (or (@view-registry k)
      (do (try-autoregister k) (@view-registry k))
      (throw (ex-info (str "headless: unknown view " k) {:view k}))))

(defn- hiccup-nodes [tree]
  (cond
    (and (vector? tree) (keyword? (first tree)))
    (let [[tag & rst] tree
          [props children] (if (map? (first rst)) [(first rst) (rest rst)] [{} rst])]
      (cons {:tag tag :props props :children (vec children)}
            (mapcat hiccup-nodes children)))
    (and (vector? tree) (fn? (first tree)))
    (try (hiccup-nodes (apply (first tree) (rest tree))) (catch Throwable _ nil))
    (coll? tree) (mapcat hiccup-nodes tree)
    :else nil))

(defn- node-text [{:keys [props children]}]
  (or (:text props) (:label props)
      (when (seq children) (apply str (keep (fn [c] (cond (string? c) c (vector? c) (node-text {:props {} :children [c]}) :else nil)) children)))))

(defn- match-node? [node sel]
  (and (or (nil? (:tag sel)) (= (:tag sel) (:tag node)))
       (or (nil? (:text sel)) (= (:text sel) (node-text node)))
       (or (nil? (:label sel)) (= (:label sel) (:label (:props node))))
       (or (nil? (:test-id sel)) (= (:test-id sel) (:test-id (:props node))))
       (or (nil? (:role sel)) (= (:role sel) (:role (:props node))))))

(defn- modal-subtree [tree]
  "When the tree has a top-level :dialog/:sheet, return that subtree so
  selectors scope to the modal (libpqq's modal registry stack)."
  (let [modals (filter #(#{:dialog :sheet} (:tag %)) (hiccup-nodes tree))]
    (when-let [m (last modals)] (:children m))))

(defn- find-nodes [tree sel] (filterv #(match-node? % sel) (hiccup-nodes (or (modal-subtree tree) tree))))
(defn- current-tree [ctx] (when-let [v (:view ctx)] ((resolve-view v))))

(defrecord Headless [state]
  p/SurfaceAdapter
  (surface-id [this] :headless)
  (capabilities [this]
    {:verbs #{:spawn :press :type :mouse-move :mouse-click :drag :scroll :screenshot :click :fill :select-option :backend-emit :key :focus :wait}
     :selectors #{:test-id :text :label :role} :state? true :capture :screenshot
     :reads #{:pixel :state :text :visible :count :value :attr}})
  (start [this ctx]
    (let [s (h/open {:width (or (first (:size ctx)) 1080)
                     :height (or (second (:size ctx)) 680)
                     :theme :dark})]
      (when-let [v (:view ctx)] (h/mount! s (resolve-view v)))
      (assoc ctx :ui s :state-fn (fn [p] ((resolve-state (:view ctx)) p)))))
  (stop [this ctx]
    (when-let [s (:ui ctx)] (try (h/close! s) (catch Throwable _ nil)))
    ctx)
  (perform [this ctx op]
    (let [s (:ui ctx) tree (current-tree ctx) verb (:verb op) sel (:target op)]
      (case verb
        :spawn nil
        :press (h/key! s (:key op))
        :type (h/type-text! s (:text op))
        :click (let [nodes (find-nodes tree sel) n (first nodes)]
                 (when (nil? n) (throw (ex-info (str "headless: no node matches " (pr-str sel)) {:verb :click :target sel})))
                 (when (:disabled (:props n))
                   (throw (ex-info "headless: click on disabled control" {:verb :click :target sel})))
                 (when-let [f (:on-click (:props n))] (f))
                 nil)
        :fill (let [n (first (find-nodes tree sel))]
                (when (nil? n) (throw (ex-info (str "headless: no node matches " (pr-str sel)) {:verb :fill :target sel})))
                (when-let [f (:on-change (:props n))] (f (:text op)))
                nil)
        :mouse-move (h/move! s [(:x op) (:y op)])
        :mouse-click (h/click! s {:x (:x op) :y (:y op) :w 1 :h 1})
        :drag (h/drag! s [(:x op) (:y op)] [(:x2 op) (:y2 op)])
        :scroll (h/scroll! s [(:x op) (:y op)] (:dy op))
        :screenshot (when-let [path (:path op)] (h/step! s 6) (h/screenshot! s path) (swap! state assoc :shot path))
        (throw (ex-info (str "headless: unknown verb " verb) {:verb verb})))
      {:ok true}))
  (read [this ctx query]
    (let [tree (current-tree ctx) sel (:target query)]
      (case (:what query)
        :state ((resolve-state (:view ctx)) (:path query))
        :screenshot (if-let [path (:path query)] (do (h/step! (:ui ctx) 6) (h/screenshot! (:ui ctx) path) path) (:shot @state))
        :pixel (h/pixel-at (:ui ctx) (:x query) (:y query))
        :visible (when-let [n (first (find-nodes tree sel))] (node-text n))
        :text (when-let [n (first (find-nodes tree sel))] (node-text n))
        :value (when-let [n (first (find-nodes tree sel))] (:value (:props n)))
        :count (count (find-nodes tree sel))
        :attr (when-let [n (first (find-nodes tree sel))] (get (:props n) (:attr query)))
        :stdout ""
        (throw (ex-info (str "headless: unknown read " (:what query)) {:what (:what query)}))))))

(defn new-headless [] (->Headless (atom {})))
