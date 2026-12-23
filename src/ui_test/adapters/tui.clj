;; TUI SurfaceAdapter: a process on a pty whose byte stream is fed through
;; the screen model, so reads answer line/region/cell queries against the
;; live char grid. Verbs: the input-side set plus :resize (real ioctl + grid
;; reset).
(ns ui_test.adapters.tui
  "TUI adapter: a process on a pty whose byte stream feeds the screen model for line/region/cell reads."
  (:require [ui_test.protocol :as p]
            [ui_test.adapters.pty :as pty]
            [ui_test.adapters.screen :as screen]
            [jolt.pty :as pty-io]))

(defrecord Tui [state]
  p/SurfaceAdapter
  (surface-id [this] :tui)
  (capabilities [this]
    {:verbs #{:type :press :send-input :send-eof :resize :spawn :screenshot}
     :selectors #{:line :region :index :contains}
     :state? true :capture :screen})
  (start [this ctx]
    (let [pair (pty-io/open-pty!)
          [rows cols] (or (:size ctx) [24 80])
          ;; size before spawn: a TUI reading the window at boot must not see 0x0.
          _ (pty-io/set-winsize! (:primary-fd pair) rows cols)
          ;; pty children inherit the parent env, which may lack TERM or carry
          ;; "dumb" (ncurses' usable? rejects it); default to xterm-256color.
          argv (into ["env" (str "TERM=" (or (:term ctx)
                                              (let [t (System/getenv "TERM")]
                                                (when (and t (not= "" t) (not= "dumb" t)) t))
                                              "xterm-256color"))]
                     (:argv ctx))
          proc (pty-io/spawn-secondary! pair argv)]
      (let [scr (atom (screen/new-screen rows cols))
            out (atom "")]
        (future
          (loop []
            (let [b (try (pty-io/read-fd (:primary-fd pair) 4096)
                         (catch Throwable _ ::err))]
              (cond
                (= b ::err) (do (Thread/sleep 50) (recur))
                (pos? (alength b))
                (let [txt (String. b)]
                  (swap! out str txt)
                  (swap! scr screen/feed! txt)
                  (recur))
                :else nil))))  ;; EOF: child gone
        (-> ctx
            (assoc :pty pair :proc proc :out out :scr scr
                   :size [rows cols])))))
  (stop [this ctx]
    (when-let [pr (:proc ctx)]
      (try (.destroyForcibly pr) (catch Throwable _ nil)))
    (when-let [pair (:pty ctx)]
      (try (pty-io/close-pty! pair) (catch Throwable _ nil)))
    ctx)
  (perform [this ctx op]
    (let [fd (:primary-fd (:pty ctx))]
      (case (:verb op)
        :type (pty-io/write-fd fd (.getBytes ^String (:text op) "UTF-8"))
        :mouse (pty-io/write-fd fd (.getBytes ^String (str (char 27) "[<0;" (inc (:x op 0)) ";" (inc (:y op 0)) "M") "UTF-8"))
        :send-input (pty-io/write-fd fd (.getBytes ^String (:text op) "UTF-8"))
        :press (pty-io/write-fd fd (.getBytes ^String (pty/key->bytes (:key op)) "UTF-8"))
        :send-eof (pty-io/write-fd fd (.getBytes "\u0004" "UTF-8"))
        :resize (do (pty-io/set-winsize! fd (:h op) (:w op))
                    (swap! (:scr ctx) screen/new-screen (:h op) (:w op))
                    (swap! (:state ctx) assoc :size [(:w op) (:h op)]))
        :spawn (when-let [pr (:proc ctx)]
                 (swap! (:state ctx) assoc :pid (.pid pr)))
        :screenshot (swap! (:state ctx) assoc :shot (vec (screen/snapshot @(:scr ctx))))
        (throw (ex-info (str "tui: unknown verb " (:verb op)) {:verb (:verb op)})))
      {:ok true}))
  (read [this ctx query]
    (let [scr @(:scr ctx)]
      (case (:what query)
        :screen-line (screen/line scr (:line query))
        :region-text (let [[x y w h] (:region query)]
                       (screen/region-text scr x y w h))
        :cell (screen/cell scr (:row query) (:col query))
        :stdout-contains (boolean (re-find (re-pattern (:value query)) @(:out ctx)))
        :state (get-in @(or (:state-atom ctx) (:state ctx)) (:path query))
        :exit-code (when-let [pr (:proc ctx)]
                     (try (let [st (.exitValue pr)] (if (neg? st) nil st))
                          (catch Throwable _ nil)))
        :size (:size ctx)
        nil)))
  p/StateProvider
  (read-state [this ctx path]
    (get-in @(or (:state-atom ctx) (:state ctx)) path))
  (watch-state [this ctx path]
    (let [at (or (:state-atom ctx) (:state ctx))
          a (atom (get-in @at path))]
      (add-watch at :ui-test-watch
                 (fn [_ _ _ _] (reset! a (get-in @at path))))
      a)))

(defn new-tui
  "Fresh tui adapter (state atom for :resize/:spawn bookkeeping)."
  []
  (Tui. (atom {})))
