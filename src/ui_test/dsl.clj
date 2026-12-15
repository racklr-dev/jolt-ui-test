;; DSL layer: macros that expand to the plan layer's normalized step
;; maps, so a hand-written case and a manifest case are the same data.
;; Validation (plan/normalize-*) runs when the case is handed to the
;; runner, not at macro expansion.
(ns ui_test.dsl
  "case/step macros expanding to normalized step maps.")

(defmacro case
  "(case \"name\" :surface kw & steps) -> {:name :surface :steps [...]}"
  [name surface & steps]
  `{:name ~name :surface ~surface :steps [~@steps]})

(defmacro do-step
  "(do-step :verb & args) -> {:do :verb :args {...}}; args are key vals."
  [verb & args]
  (when (odd? (count args))
    (throw (ex-info "do-step: odd number of args" {:args args})))
  `{:do ~verb :args ~(apply hash-map args)})

(defmacro goto [url] `{:do :goto :url ~url})
(defmacro click [target] `{:do :click :target ~target})
(defmacro fill [target text] `{:do :fill :target ~target :text ~text})
(defmacro type-text [target text] `{:do :type :target ~target :text ~text})
(defmacro press [target key] `{:do :press :target ~target :key ~key})
(defmacro hover [target] `{:do :hover :target ~target})
(defmacro select [target value] `{:do :select :target ~target :value ~value})
(defmacro resize [w h] `{:do :resize :width ~w :height ~h})
(defmacro send-input [text] `{:do :send-input :text ~text})
(defmacro send-eof [] `{:do :send-eof})
(defmacro spawn [argv] `{:do :spawn :argv ~argv})
(defmacro screenshot [path] `{:do :screenshot :path ~path})

(defmacro expect [kw & args]
  "(expect :visible target) -> {:expect :visible :target ...}; extra
   args are key vals merged into the step."
  (when (odd? (count args))
    (throw (ex-info "expect: odd number of args" {:args args})))
  `(into {:expect ~kw} ~(apply hash-map args)))

(defmacro wait [kw & args]
  "(wait :wait-for target) -> {:wait :wait-for :target ...}; extra
   args are key vals merged into the step."
  (when (odd? (count args))
    (throw (ex-info "wait: odd number of args" {:args args})))
  `(into {:wait ~kw} ~(apply hash-map args)))

(defmacro group [& steps]
  "(group s1 s2) -> {:group [s1 s2]}"
  `{:group [~@steps]})
