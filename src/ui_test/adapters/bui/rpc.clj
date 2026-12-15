;; BUI RPC transport: line-delimited EDN over a child process's stdio.
;; Requests {:id n :verb ... :args {...}} go out as one line; the driver
;; answers with {:id n :result ...} or {:id n :error "..."} on its stdout.
(ns ui_test.adapters.bui.rpc
  "BUI RPC client: line-delimited EDN over a child process's stdio; start/call/close."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io])
  (:import [java.io BufferedReader PrintWriter]
           [java.lang ProcessBuilder]))

(defrecord Rpc [proc ^BufferedReader in ^PrintWriter out next-id])

(defn start
  "Spawn argv as the driver; returns an Rpc."
  [argv]
  (let [pb (ProcessBuilder. (into-array String argv))
        proc (.start pb)
        in (BufferedReader. (io/reader (.getInputStream proc)))
        out (PrintWriter. (.getOutputStream proc))]
    (->Rpc proc in out (atom 0))))

(defn- send! [^Rpc r form]
  (.println ^PrintWriter (:out r) (pr-str form))
  (.flush ^PrintWriter (:out r)))

(defn call
  "One request/response round trip; throws on :error or timeout-free EOF."
  ([r verb args] (call r verb args 5000))
  ([r verb args _ms]
   (let [id (swap! (:next-id r) inc)
         _ (send! r {:id id :verb verb :args args})]
     (loop []
       (let [line (.readLine ^BufferedReader (:in r))]
         (when (nil? line)
           (throw (ex-info "rpc: driver closed stdout" {:verb verb})))
         (let [msg (edn/read-string line)]
           (if (= id (:id msg))
             (if-let [e (:error msg)]
               (throw (ex-info (str "rpc: " e) {:verb verb :error e}))
               (:result msg))
             (recur))))))))

(defn close
  "Close stdin, wait for exit, return exit code."
  [^Rpc r]
  (.close ^PrintWriter (:out r))
  (try (.waitFor ^Process (:proc r)) (catch Throwable _ -1)))
