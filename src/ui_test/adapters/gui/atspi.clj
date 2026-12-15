;; AT-SPI2 FFI bindings (libatspi.so.0) plus a small tree-walk/click/text
;; layer on top. A11y env: GTK apps expose AT-SPI unless GTK_A11Y=none;
;; the bus comes from the session DBus (AT_SPI_BUS or the X11 root window
;; property), so headless runs need a session bus (see T3.4 recipes).
(ns ui_test.adapters.gui.atspi
  "AT-SPI GUI adapter: FFI bindings for init, tree walk and action dispatch."
  (:require [jolt.ffi :as ffi]))

(ffi/load-system-library "atspi")

;; --- raw bindings -------------------------------------------------------------
(ffi/defcfn init            "atspi_init"            [] :void)
(ffi/defcfn n-children      "atspi_accessible_get_child_count" [:pointer] :int)
(ffi/defcfn child-at        "atspi_accessible_get_child_at_index" [:pointer :int] :pointer)
(ffi/defcfn acc-name        "atspi_accessible_get_name" [:pointer] :string)
(ffi/defcfn role-name       "atspi_accessible_get_role_name" [:pointer] :string)
(ffi/defcfn parent          "atspi_accessible_get_parent" [:pointer] :pointer)
(ffi/defcfn n-actions       "atspi_action_get_n_actions" [:pointer] :int)
(ffi/defcfn action-name     "atspi_action_get_action_name" [:pointer :int] :string)
(ffi/defcfn do-action       "atspi_action_do_action_index" [:pointer :int] :int)
(ffi/defcfn get-text        "atspi_text_get_text" [:pointer :int :int] :string)

;; --- tree walk ------------------------------------------------------------------
(defn init!
  "Bring AT-SPI up; safe to call repeatedly."
  []
  (init)
  :ok)

(defn children
  "Direct child accessibles of acc, in order."
  [acc]
  (let [n (n-children acc)]
    (mapv #(child-at acc %) (range n))))

(defn walk
  "Depth-first sequence of acc and every descendant."
  [acc]
  (mapcat (fn [c] (cons c (walk c))) (children acc)))

(defn find-by
  "First accessible under acc satisfying pred, or nil."
  [acc pred]
  (some (fn [a] (if (pred a) a (find-by a pred))) (cons acc (children acc))))

(defn by-role-name
  "First accessible whose role name equals rn (e.g. \"push button\")."
  [acc rn]
  (find-by acc #(= rn (role-name %))))

(defn by-name
  "First accessible whose accessible name equals n."
  [acc n]
  (find-by acc #(= n (acc-name %))))

;; --- actions and text -----------------------------------------------------------
(defn actions
  "Action names a widget offers (\"click\", \"press\", ...)."
  [acc]
  (let [n (n-actions acc)]
    (mapv #(action-name acc %) (range n))))

(defn click!
  "Invoke the \"click\" action (or the first one if there is no click)."
  [acc]
  (let [as (actions acc)
        idx (first (keep-indexed (fn [i a] (when (= a "click") i)) as))
        i (or idx (when (seq as) 0))]
    (when (some? i) (do-action acc i))
    (some? i)))

(defn text
  "Accessible text of acc via the AtspiText interface."
  [acc]
  (get-text acc 0 -1))
