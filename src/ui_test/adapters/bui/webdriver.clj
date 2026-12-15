;; ui_test.adapters.bui.webdriver
(ns ui_test.adapters.bui.webdriver
  "Fallback BUI adapter: W3C WebDriver over HTTP (no node needed).
   Minimal verbs: session, goto, find-element, click, fill. Works
   against any WebDriver-compatible server (chromedriver, geckodriver)."
  (:require [clojure.data.json :as json])
  (:import [java.net.URI HttpClient HttpRequest HttpResponse]
           [java.net.http HttpRequest$BodyPublishers]))

(defrecord Webdriver [^HttpClient client base session])

(defn start
  "base is like http://localhost:9515; creates a session, returns Webdriver."
  [base]
  (let [c (HttpClient/newHttpClient)
        req (HttpRequest/newBuilder (URI/create (str base "/session"))
              .POST (HttpRequest$BodyPublishers/ofString "{}"))
        resp (.send c (.header req "Content-Type" "application/json")
                    (HttpResponse$BodyHandlers/ofString))]
    (when (not= 200 (.statusCode resp))
      (throw (ex-info "webdriver: session failed" {:body (.body resp)})))
    (let [sid (get-in (json/read-str (.body resp)) ["value" "sessionId"])]
      (->Webdriver c base sid))))

(defn- req [^Webdriver w method path body]
  (let [rb (HttpRequest/newBuilder (URI/create (str (:base w) path)))
        rb (if body (.header rb "Content-Type" "application/json") rb)
        rb (cond
             (= method :post) (.POST rb (HttpRequest$BodyPublishers/ofString (or body "{}")))
             (= method :delete) (.DELETE rb)
             :else (.GET rb))]
    (-> (.send (:client w) (.build rb)) (.body))))

(defn goto [^Webdriver w url]
  (req w :post (str "/session/" (:session w) "/url") (json/write-str {:url url}))
  nil)

(defn- find-el [^Webdriver w using value]
  (let [body (json/write-str {:using using :value value})
        r (json/read-str (req w :post (str "/session/" (:session w) "/element") body))]
    (get-in r ["value" "element-6066-11e4-a52e-4f735466cecf"] (get-in r ["value" "ELEMENT"]))))

(defn click [^Webdriver w target]
  (let [id (find-el w "css selector" (if (= :test-id (:sel target))
                                    (str "[data-test-id=\"" (:value target) "\"]")
                                    (:value target)))]
    (req w :post (str "/session/" (:session w) "/element/" id "/click") nil))
  nil)

(defn fill [^Webdriver w target text]
  (let [id (find-el w "css selector" (if (= :test-id (:sel target))
                                    (str "[data-test-id=\"" (:value target) "\"]")
                                    (:value target)))]
    (req w :post (str "/session/" (:session w) "/element/" id "/value")
         (json/write-str {:value [text]})))
  nil)

(defn close [^Webdriver w]
  (req w :delete (str "/session/" (:session w)) nil))
