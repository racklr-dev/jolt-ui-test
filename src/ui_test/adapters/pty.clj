;; PTY SurfaceAdapter: drives any process on a pseudo-terminal. Verbs are the
;; input-side ones (:type :press :send-input :send-eof :resize :spawn
;; :screenshot); reads answer from the accumulated stdout and exit code. The
;; screen-tier parser (T2.1) will upgrade :screenshot/:screen-line later.
(ns ui_test.adapters.pty
  "jolt-pty wrapper: spawn/write/read/resize/wait-exit/kill behind one namespace."
  (:require [ui_test.protocol :as p]
            [ui_test.ansi :as ansi]
            [jolt.pty :as pty]))

(def key-bytes
  "Press-key name -> bytes written to the pty."
  {:enter "\r" :tab "\t" :backspace "\u007f" :esc "\u001b" :space " "
   :up "\u001b[A" :down "\u001b[B" :right "\u001b[C" :left "\u001b[D"
   :home "\u001b[H" :end "\u001b[F" :pageup "\u001b[5~" :pagedown "\u001b[6~"
   :delete "\u001b[3~" :insert "\u001b[2~" :ctrl-c "\u0003" :ctrl-d "\u0004"
   :ctrl-l "\u000c" :ctrl-z "\u001a"
   ;; function keys and modified arrows, so a TUI's accelerators can be pressed
   :f1 "\u001bOP" :f2 "\u001bOQ" :f3 "\u001bOR" :f4 "\u001bOS" :f5 "\u001bOT"
   :f6 "\u001bOU" :f7 "\u001bOV" :f8 "\u001bOW"
   :ctrl-left "\u001b[1;5D" :ctrl-right "\u001b[1;5C"
   :alt-left "\u001b[1D" :alt-right "\u001b[1C"})

(defn key->bytes
  [k]
  (if-let [b (get key-bytes (if (keyword? k) k (keyword k)))]
    b
    (if (string? k) k (when k (str k)))))

(defrecord Pty [state]
  p/SurfaceAdapter
  (surface-id [this] :pty)
  (capabilities [this]
    {:verbs #{:type :press :send-input :send-eof :resize :spawn :screenshot}
     :selectors #{} :state? false :capture :stdout})
  (start [this ctx]
    (let [pair (pty/open-pty!)
          [rows cols] (or (:size ctx) [24 80])
          proc (pty/spawn-secondary! pair (:argv ctx))]
      (pty/set-winsize! (:primary-fd pair) rows cols)
      (let [out (atom "")]
        (future
          (try (loop []
                 (let [b (pty/read-fd (:primary-fd pair) 4096)]
                   (when (pos? (alength b))
                     (swap! out str (String. b))
                     (recur))))
               (catch Throwable _ nil)))
        (-> ctx
            (assoc :pty pair :proc proc :out out
                   :size [rows cols])))))
  (stop [this ctx]
    (when-let [pr (:proc ctx)]
      (try (.destroy pr) (catch Throwable _ nil)))
    (when-let [pair (:pty ctx)]
      (try (pty/close-pty! pair) (catch Throwable _ nil)))
    ctx)
  (perform [this ctx op]
    (let [fd (:primary-fd (:pty ctx))]
      (case (:verb op)
        :type (pty/write-fd fd (.getBytes ^String (:text op) "UTF-8"))
        :send-input (pty/write-fd fd (.getBytes ^String (:text op) "UTF-8"))
        :press (pty/write-fd fd (.getBytes ^String (key->bytes (:key op)) "UTF-8"))
        :send-eof (pty/write-fd fd (.getBytes "\u0004" "UTF-8"))
        :resize (do (pty/set-winsize! fd (:h op) (:w op))
                    (swap! (:state ctx) assoc :size [(:w op) (:h op)]))
        :spawn (when-let [pr (:proc ctx)]
                 (swap! (:state ctx) assoc :pid (.pid pr)))
        :screenshot (swap! (:state ctx) assoc :shot @(:out ctx))
        (throw (ex-info (str "pty: unknown verb " (:verb op)) {:verb (:verb op)})))
      {:ok true}))
  (read [this ctx query]
    (case (:what query)
      :stdout-contains (boolean (re-find (re-pattern (:value query))
                                                 (if (:raw-stdout ctx) @(:out ctx) (ansi/strip-ansi @(:out ctx)))))
      :stdout (if (:raw-stdout ctx) @(:out ctx) (ansi/strip-ansi @(:out ctx)))
      :exit-code (when-let [pr (:proc ctx)]
                   (try (let [st (.exitValue pr)] (if (neg? st) nil st))
                        (catch Throwable _ nil)))
      :size (:size ctx)
      nil)))

(defn new-pty
  "Fresh pty adapter (state atom for :resize/:spawn bookkeeping)."
  []
  (Pty. (atom {})))
