;; ui_test.adapters.bui.webdriver
(ns ui_test.adapters.bui.webdriver
  "Fallback BUI adapter: W3C WebDriver over HTTP (no node needed).
   Minimal verbs: session, goto, find-element, click, fill, text, value.
   Works against any WebDriver-compatible server (chromedriver,
   geckodriver). Speaks HTTP over a raw Socket so it runs on any JVM,
   including ones without an http URL protocol handler."
  (:require [clojure.data.json :as json]
            [clojure.java.io :as io]
            [ui_test.protocol :as p])
  (:import [java.net Socket]
           [java.io BufferedReader PrintWriter]))

(defrecord Webdriver [base session])

(defn- parse-base [base]
  (let [m (re-find #"http://([^:/]+):(\d+)" base)]
    [(nth m 1) (Integer/parseInt (nth m 2))]))

(defn- socket-http [base method path body]
  (let [[host port] (parse-base base)
        s (Socket. host port)
        _ (.setSoTimeout s 5000)
        os (.getOutputStream s)
        hdr (str (clojure.string/upper-case (name method)) " " path " HTTP/1.1\r\n"
                 "Host: " host ":" port "\r\n"
                 (when body (str "Content-Type: application/json\r\n"
                                 "Content-Length: " (count body) "\r\n"))
                 "Connection: close\r\n\r\n")
        _ (.write os (.getBytes (str hdr (or body "")) "UTF-8"))
        _ (.flush os)
        in (BufferedReader. (io/reader (.getInputStream s)))
        status (.readLine in)
        code (Integer/parseInt (second (clojure.string/split status #"\s+")))
        _ (loop [] (when (seq (.readLine in)) (recur)))
        sb (StringBuilder.)]
    (loop [] (when-let [l (.readLine in)] (.append sb l) (.append sb "\n") (recur)))
    (.close s)
    {:code code :body (str sb)}))

(defn start
  "base is like http://localhost:9515; creates a session, returns Webdriver."
  [base]
  (let [r (socket-http base :post "/session" "{}")
        sid (get-in (json/read-str (:body r)) ["value" "sessionId"])]
    (when (not= 200 (:code r))
      (throw (ex-info "webdriver: session failed" {:body (:body r)})))
    (->Webdriver base sid)))

(defn- req [^Webdriver w method path body] (:body (socket-http (:base w) method path body)))

(defn goto [^Webdriver w url]
  (req w :post (str "/session/" (:session w) "/url") (json/write-str {:url url}))
  nil)

(defn- find-el [^Webdriver w using value]
  (let [body (json/write-str {:using using :value value})
        r (json/read-str (req w :post (str "/session/" (:session w) "/element") body))]
    (get-in r ["value" "element-6066-11e4-a52e-4f735466cecf"] (get-in r ["value" "ELEMENT"]))))

(defn- css-of [target]
  (cond
    (= :test-id (:sel target)) (str "[data-test-id=\"" (:value target) "\"]")
    (:test-id target) (str "[data-test-id=\"" (:test-id target) "\"]")
    (:css target) (:css target)
    :else (:value target)))

(defn click [^Webdriver w target]
  (let [id (find-el w "css selector" (css-of target))]
    (req w :post (str "/session/" (:session w) "/element/" id "/click") nil))
  nil)

(defn fill [^Webdriver w target text]
  (let [id (find-el w "css selector" (css-of target))]
    (req w :post (str "/session/" (:session w) "/element/" id "/value")
         (json/write-str {:value [text]})))
  nil)

(defn read-text [^Webdriver w target]
  (let [id (find-el w "css selector" (css-of target))]
    (get (json/read-str (req w :post (str "/session/" (:session w) "/element/" id "/text") nil)) "value")))

(defn read-value [^Webdriver w target]
  (let [id (find-el w "css selector" (css-of target))]
    (get (json/read-str (req w :get (str "/session/" (:session w) "/element/" id "/attribute/value") nil)) "value")))

(defn close [^Webdriver w]
  (req w :delete (str "/session/" (:session w)) nil))

(extend-type Webdriver
  p/SurfaceAdapter
  (surface-id [_] :bui)
  (capabilities [_]
    {:verbs #{:goto :click :fill} :selectors #{:css :test-id}
     :state? false :capture false})
  (start [this ctx] this)
  (stop [this ctx] ctx)
  (perform [this ctx op]
    (let [verb (:verb op)]
      (case verb
        :goto (goto this (:url op))
        :click (click this (:target op))
        :fill (fill this (:target op) (or (:text op) (:value op)))
        (throw (ex-info (str "webdriver: unknown verb " verb) {:verb verb})))
      {:ok true}))
  (read [this ctx q]
    (case (:what q)
      :text (read-text this (:target q))
      :value (read-value this (:target q))
      (throw (ex-info (str "webdriver: unknown query " (:what q)) q)))))
