;; CUI SurfaceAdapter: drives a command-line process on a pty. stdout+stdin
;; ride the pty; stderr is redirected to a temp file so :stderr-contains can
;; answer independently. Verbs are the input-side set; reads answer from the
;; accumulated stdout, the stderr file, and the exit code.
(ns ui_test.adapters.cui
  "CUI adapter: a plain process on a pty with ANSI stripping for stdout reads."
  (:require [ui_test.protocol :as p]
            [ui_test.ansi :as ansi]
            [ui_test.adapters.pty :as pty]
            [jolt.pty :as pty-io]))

(defrecord Cui [state]
  p/SurfaceAdapter
  (surface-id [this] :cui)
  (capabilities [this]
    {:verbs #{:type :press :send-input :send-eof :resize :spawn :screenshot}
     :selectors #{} :state? false :capture :stdout})
  (start [this ctx]
    (let [pair (pty-io/open-pty!)
          [rows cols] (or (:size ctx) [24 80])
          err-file (java.io.File/createTempFile "uitest-stderr" ".log")
          err-path (.getAbsolutePath err-file)
          name (:secondary-name pair)
          wrapper (str "exec \"$@\" 0<" name " 1>" name " 2>" err-path)
          args (concat ["setsid" "sh" "-c" wrapper "sh"] (map str (:argv ctx)))
          proc (.start (ProcessBuilder. (into-array String args)))]
      (pty-io/set-winsize! (:primary-fd pair) rows cols)
      (let [out (atom "")]
        (future
          (try (loop []
                 (let [b (pty-io/read-fd (:primary-fd pair) 4096)]
                   (when (pos? (alength b))
                     (swap! out str (String. b))
                     (recur))))
               (catch Throwable _ nil)))
        (-> ctx
            (assoc :pty pair :proc proc :out out :err-file err-file
                   :size [rows cols])))))
  (stop [this ctx]
    (when-let [pr (:proc ctx)]
      (try (.destroy pr) (catch Throwable _ nil)))
    (when-let [pair (:pty ctx)]
      (try (pty-io/close-pty! pair) (catch Throwable _ nil)))
    ctx)
  (perform [this ctx op]
    (let [fd (:primary-fd (:pty ctx))]
      (case (:verb op)
        :type (pty-io/write-fd fd (.getBytes ^String (:text op) "UTF-8"))
        :send-input (pty-io/write-fd fd (.getBytes ^String (:text op) "UTF-8"))
        :press (pty-io/write-fd fd (.getBytes ^String (pty/key->bytes (:key op)) "UTF-8"))
        :send-eof (pty-io/write-fd fd (.getBytes "\u0004" "UTF-8"))
        :resize (do (pty-io/set-winsize! fd (:h op) (:w op))
                    (swap! (:state ctx) assoc :size [(:w op) (:h op)]))
        :spawn (when-let [pr (:proc ctx)]
                 (swap! (:state ctx) assoc :pid (.pid pr)))
        :screenshot (swap! (:state ctx) assoc :shot @(:out ctx))
        (throw (ex-info (str "cui: unknown verb " (:verb op)) {:verb (:verb op)})))
      {:ok true}))
  (read [this ctx query]
    (case (:what query)
      :stdout (if (:raw-stdout ctx) @(:out ctx) (ansi/strip-ansi @(:out ctx)))
      :stdout-contains (boolean (re-find (re-pattern (:value query))
                                                 (if (:raw-stdout ctx) @(:out ctx) (ansi/strip-ansi @(:out ctx)))))
      :stderr (try (slurp (:err-file ctx)) (catch Throwable _ ""))
      :stderr-contains (boolean (re-find (re-pattern (:value query))
                                         (try (slurp (:err-file ctx))
                                              (catch Throwable _ ""))))
      :exit-code (when-let [pr (:proc ctx)]
                   (try (let [st (.exitValue pr)] (if (neg? st) nil st))
                        (catch Throwable _ nil)))
      :size (:size ctx)
      nil)))

(defn new-cui
  "Fresh cui adapter (state atom for :resize/:spawn bookkeeping)."
  []
  (Cui. (atom {})))
