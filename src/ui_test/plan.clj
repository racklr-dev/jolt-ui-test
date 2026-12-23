;; Plan layer: pure data. Macros and manifests both expand to these
;; normalized step maps; capability validation runs here so unsupported
;; verbs/selectors fail at plan time, naming the surface, never mid-run.
(ns ui_test.plan
  "Case/step/action model and plan-time capability validation.")

(def verb-set
  "The v1 action verbs."
  #{:goto :click :fill :type :press :hover :select :resize :send-input
    :send-eof :spawn :screenshot :mouse-move :mouse-click :drag :scroll
    :right-click :key :focus :wait :backend-emit :select-option})

(def expect-set
  "The v1 expect keywords."
  #{:visible :hidden :text :value :attr :count :line :region :state
    :exit-code :stdout-contains :stderr-contains :screenshot :pixel-match
    :role :name :enabled :disabled :focused :selected :no-raw-widgets
    :no-raw-html-element :computed-style :not-clipped :bounds :window-state
    :value-matches :state-path :state-exists :state-absent :log-absent
    :no-text-matches :activedescendant :expanded :checked :live :modal
    :backend-request-count :visible-or-empty :count-≥ :text-matches})

(def wait-set
  "The v1 wait keywords."
  #{:wait-for :wait-until :wait-idle :wait-until-state})

(def meta-set
  "The v1 meta steps (libpqq's @ls / @sleep analogue)."
  #{:list-targets :dump-registry})

(defn normalize-step
  "Validate one step map {:do kw} | {:expect kw} | {:wait kw} | {:group
[step*]}; returns it unchanged or throws ex-info with an exact :path."
  ([step] (normalize-step step []))
  ([step path]
   (when-not (map? step)
     (throw (ex-info (str "step at " path " is not a map") {:path path})))
   (cond
     (:group step)
     (doseq [[i s] (map-indexed vector (:group step))]
       (normalize-step s (conj (vec path) :group i)))
     (:do step)
     (when-not (verb-set (:do step))
       (throw (ex-info (str "unknown verb " (:do step) " at " path)
                       {:path (conj (vec path) :do) :verb (:do step)})))
     (:expect step)
     (when-not (expect-set (:expect step))
       (throw (ex-info (str "unknown expect " (:expect step) " at " path)
                       {:path (conj (vec path) :expect) :expect (:expect step)})))
     (:wait step)
     (when-not (wait-set (:wait step))
       (throw (ex-info (str "unknown wait " (:wait step) " at " path)
                       {:path (conj (vec path) :wait) :wait (:wait step)})))
     (:wait-for step)
     (when-not (expect-set (:wait-for step))
       (throw (ex-info (str "unknown wait-for " (:wait-for step) " at " path)
                       {:path (conj (vec path) :wait-for) :wait (:wait-for step)})))
     (:meta step)
     (when-not (meta-set (:meta step))
       (throw (ex-info (str "unknown meta " (:meta step) " at " path)
                       {:path (conj (vec path) :meta) :meta (:meta step)})))
     :else
     (throw (ex-info (str "step at " path " has no :do/:expect/:wait/:group/:meta")
                     {:path path :step step})))
   step))

(defn normalize-case
  "Validate a case map {:name :surface? :steps [step*]}; returns it."
  [case]
  (when-not (string? (:name case))
    (throw (ex-info "case :name must be a string" {:case case})))
  (doseq [[i s] (map-indexed vector (:steps case))]
    (normalize-step s [:cases (:name case) :steps i]))
  case)

(defn- verb-error
  "Error string when step s's verb is unsupported on surface, else nil."
  [i s surface verbs]
  (when (and (:do s) (not (verbs (:do s))))
    (str "surface " surface " does not support " (:do s) " (step " i ")")))

(defn- state-error
  "Error string when step s expects :state but caps lacks :state?."
  [i s surface state?]
  (when (and (= :state (:expect s)) (not state?))
    (str "surface " surface " does not support :state (step " i ")")))

(defn- selector-errors
  "Error strings for selector keys of s that caps does not support."
  [i s surface sels]
  (when (:target s)
    (keep (fn [k]
            (when-not (sels k)
              (str "selector " k " unsupported by " surface " (step " i ")")))
          (keys (:target s)))))

(defn validate-capabilities
  "Check every step against capability map caps {:verbs :selectors
:state?}; returns a vector of error strings naming the surface, empty
when the plan is admissible."
  [surface caps steps]
  (let [verbs (:verbs caps)
        sels (:selectors caps)
        state? (:state? caps)]
    (mapcat (fn [[i s]]
             (remove nil? (concat (vector (verb-error i s surface verbs))
                         (vector (state-error i s surface state?))
                         (selector-errors i s surface sels))))
          (map-indexed vector steps))))

(defn validate-plan
  "Validate a whole case against caps; throws ex-info {:errors [...]}
when any step is inadmissible."
  [case caps]
  (normalize-case case)
  (let [errors (validate-capabilities (:surface case) caps (:steps case))]
    (when (seq errors)
      (throw (ex-info (str "plan rejected for surface " (:surface case))
                      {:errors errors :case (:name case)})))))

(defn- props-of
  "The props map of a hiccup node vector, else nil."
  [t] (when (and (vector? t) (keyword? (first t)) (map? (second t))) (second t)))

(defn duplicate-test-ids
  "Given a hiccup tree, return the :test-id values that appear more than
once (libpqq makes duplicate names fatal). Empty when uniquely named."
  [tree]
  (let [ids (keep (fn [n] (:test-id (props-of n))) (tree-seq coll? seq tree))]
    (vec (distinct (filter #(> (count (filter #{%} ids)) 1) ids)))))
