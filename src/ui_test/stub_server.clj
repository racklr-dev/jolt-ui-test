;; ui_test.stub-server — a canned HTTP model-API server for replay sessions.
;; pytest-httpx/nock style: an EDN fixture lists responses; the server matches
;; incoming requests by path substring (and optional body match) and replies
;; with a status and either a body or a list of SSE chunks. Raw ServerSocket so
;; it works on jolt native (no com.sun.net.httpserver there).
(ns ui_test.stub-server
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.java.io :as io])
  (:import [java.net ServerSocket Socket]
           [java.io BufferedReader OutputStreamWriter]
           [java.nio.charset StandardCharsets]))

(defn- sse-body [chunks]
  (str (str/join "" (map #(str "data: " % "\n\n") chunks)) "data: [DONE]\n\n"))

(defn- match? [resp path body]
  (and (or (nil? (:path resp)) (str/includes? path (:path resp)))
       (or (nil? (:match resp)) (str/includes? (or body "") (:match resp)))))

(defn- respond! [^Socket s ^String out ^long status]
  (let [w (OutputStreamWriter. (.getOutputStream s) StandardCharsets/UTF_8)]
    (.write w (str "HTTP/1.1 " status " OK\r\nContent-Type: text/event-stream\r\nContent-Length: " (count out) "\r\nConnection: close\r\n\r\n"))
    (.write w out)
    (.flush w)))

(defn- serve! [^ServerSocket ss responses]
  (while true
    (let [s (.accept ss)
          r (BufferedReader. (java.io.InputStreamReader. (.getInputStream s) StandardCharsets/UTF_8))
          req-line (.readLine r)
          path (nth (str/split (or req-line "") #" ") 1 "/")
          _ (dotimes [i 20] (.readLine r)) ;; remaining headers
          resp (first (filter #(match? % path "") responses))
          out (if (:sse resp) (sse-body (:sse resp)) (or (:body resp) ""))]
      (respond! s out (or (:status resp) 200))
      (.close s))))

(defn start
  "Start a stub server on an ephemeral port; returns {:server :port :url}.
  :responses is the EDN fixture vector."
  [& [{:keys [responses port] :or {port 0}}]]
  (let [ss (ServerSocket. (int port))]
    (future (serve! ss (vec responses)))
    {:server ss :port (.getLocalPort ss) :responses (vec responses)
     :url (str "http://127.0.0.1:" (.getLocalPort ss) "/v1")}))

(defn stop [m] (when-let [s (:server m)] (.close s)) m)

(defn replay
  "The canned response body the stub would send for a path — the req/resp the
  fixture declares, without a socket."
  [m path] (let [r (first (filter #(match? % path "") (:responses m)))]
            (if (:sse r) (sse-body (:sse r)) (or (:body r) ""))))

(defn load-fixture [path] (edn/read-string (slurp path)))
