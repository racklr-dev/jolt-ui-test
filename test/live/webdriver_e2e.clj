;; Live webdriver fallback e2e (T7.2): a ServerSocket-based W3C WebDriver
;; mock stands in for chromedriver; the same manifest shape runs through
;; the webdriver SurfaceAdapter and must pass, mirroring the playwright e2e.
(ns live.webdriver-e2e
  (:require [ui_test.adapters.bui.webdriver :as wd]
            [ui_test.spec :as spec]
            [ui_test.runner :as runner]
            [clojure.data.json :as json]
            [clojure.java.io :as io])
  (:import [java.net ServerSocket]
           [java.io BufferedReader PrintWriter]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(def filled (atom ""))

(defn- respond [^java.io.OutputStream os code body]
  (let [hdr (str "HTTP/1.1 " code " OK\r\nContent-Type: application/json\r\n"
                 "Content-Length: " (count body) "\r\nConnection: close\r\n\r\n")]
    (.write os (.getBytes (str hdr body) "UTF-8"))
    (.flush os)))

(defn- handle [s]
  (let [in (BufferedReader. (io/reader (.getInputStream s)))
        os (.getOutputStream s)
        req (.readLine in)]
    (when req
      (let [parts (clojure.string/split req #"\s+")
            path (nth parts 1)
            _ (loop [] (when (seq (.readLine in)) (recur)))
            resp (cond
                   (= path "/session") "{\"value\":{\"sessionId\":\"s1\"}}"
                   (.contains path "/attribute/value") (json/write-str {:value @filled})
                   (.contains path "/text") "{\"value\":\"go\"}"
                   (.contains path "/click") "{}"
                   (.contains path "/value") (do (reset! filled "hello") "{}")
                   (.endsWith path "/element") "{\"value\":{\"element-6066-11e4-a52e-4f735466cecf\":\"e1\"}}"
                   :else "{}")]
        (respond os 200 resp)))))

(def sock (ServerSocket. 0))
(def base (str "http://127.0.0.1:" (.getLocalPort sock)))
(def stop? (atom false))
(let [t (Thread. (fn []
                   (while (not @stop?)
                     (try
                       (let [s (.accept sock)]
                         (try (handle s) (finally (.close s))))
                       (catch Exception _ nil)))))]
  (.setDaemon t true) (.start t))

(def manifest
  {:cases [{:name "wd-e2e" :surface :bui
            :steps [{:do :goto :url "http://x/"}
                    {:do :fill :target {:test-id "name"} :text "hello"}
                    {:do :click :target {:test-id "go"}}
                    {:expect :value :target {:test-id "name"} :value "hello"}]}]})

(spit "target/wd_e2e.edn" (pr-str manifest))
(def w (wd/start base))
(def run (runner/run-manifest (spec/prepare "target/wd_e2e.edn") (fn [_] w)))
(check "status" :passed (:status (first (:results run))))
(check "no-failed" false (boolean (some #(= :failed (:status %)) (:results run))))
(wd/close w)
(reset! stop? true) (.close sock)
(println "live webdriver-e2e OK")
