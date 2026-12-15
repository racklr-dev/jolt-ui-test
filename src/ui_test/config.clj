;; Config layer: defaults + profile merge. :ci profile turns on the
;; :on-fail capture policy, console reporter, and longer timeouts.
(ns ui_test.config
  "Defaults + profile merge.")

(def defaults
  "Base config every run starts from."
  {:artifacts-dir "artifacts"
   :reporter :console
   :capture :on-fail
   :timeout-ms 5000
   :interval-ms 50
   :retries 0})

(def profiles
  "Named profile overrides merged over defaults."
  {:ci {:capture :on-fail
        :reporter :console
        :timeout-ms 10000
        :retries 1}})

(defn config
  "Merged config: defaults, then profile (if any), then explicit opts."
  ([] defaults)
  ([profile] (merge defaults (get profiles profile)))
  ([profile opts] (merge (config profile) opts)))
