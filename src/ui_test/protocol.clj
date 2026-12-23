;; Adapter protocol for ui-test: one SurfaceAdapter per surface technology,
;; one optional StateProvider for ratom-driven UIs. perform/read keep the
;; protocol small; capability sets keep it discoverable so plan.clj can
;; reject unsupported verbs/selectors at plan time.
(ns ui_test.protocol
  "SurfaceAdapter and StateProvider protocols plus capability-map helpers."
  (:require [clojure.set :as set]))

(defprotocol SurfaceAdapter
  "A surface technology's test driver. One implementation per surface
(:cui, :tui, :gui, :bui, :fake). All methods receive ctx, the session
context map (:argv :env :cwd :size :url :app :adapter opts)."
  (surface-id [this]
    "The surface keyword this adapter drives: :cui | :tui | :gui | :bui | :fake.")
  (capabilities [this]
    "Capability map: {:verbs #{...} :selectors #{...} :state? bool
:capture :screenshot|:screen|:stdout}. Validated against at plan time.")
  (start [this ctx]
    "Bring the surface up (spawn process, open page, ...). Returns ctx
updated with adapter-owned handles (pid, channel, ...).")
  (stop [this ctx]
    "Tear the surface down; must not hang — kill children, close fds.")
  (perform [this ctx op]
    "Execute one action op {:verb ... :target ... :args ...}. Returns
{:ok true} or throws ex-info with {:verb :target :reason}.")
  (read [this ctx query]
    "Answer one read query {:what :text|:value|:count|:attr|:screen-line
:region-text|:state|:exit-code|:stdout-contains ...}. Returns the value."))

(defprotocol StateProvider
  "Optional state-tier access for ratom-driven UIs: read or watch app
state without rendering."
  (read-state [this ctx path]
    "Read state at path (a vector of keywords) from the live app state.")
  (watch-state [this ctx path]
    "Register a push notification on path; returns a channel/atom."))

(def verb-set
  "The v1 verb set every adapter's :verbs must be a subset of."
  #{:goto :click :fill :type :press :hover :select :resize :send-input
    :send-eof :spawn :screenshot :right-click :key :focus :wait :scroll
    :backend-emit :select-option})

(def selector-set
  "The v1 selector set every adapter's :selectors must be a subset of."
  #{:role :name :text :css :xpath :test-id :object-name :region :cell
    :line :path :index :contains :label :test-id-prefix})

(defn valid-capabilities?
  "True when caps is a map whose :verbs/:selectors are subsets of the v1
sets. Used by conformance tests for every adapter."
  [caps]
  (and (map? caps)
       (set? (:verbs caps)) (set/subset? (:verbs caps) verb-set)
       (set? (:selectors caps)) (set/subset? (:selectors caps) selector-set)))
