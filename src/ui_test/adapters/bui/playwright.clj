;; ui_test.adapters.bui.playwright
(ns ui_test.adapters.bui.playwright
  "Clojure-side BUI adapter: wraps the node Playwright driver (rpc.clj)
   with verb functions. Targets are {:sel :css|:test-id|:role :value ...}."
  (:require [ui_test.adapters.bui.rpc :as rpc]))

(defrecord Playwright [rpc])

(defn start
  "Spawn the driver (argv defaults to node + drivers/playwright_driver.js)."
  ([] (start ["node" "drivers/playwright_driver.js"]))
  ([argv] (->Playwright (rpc/start argv))))

(defn goto [^Playwright p url] (rpc/call (:rpc p) :goto {:url url}))
(defn click [^Playwright p target] (rpc/call (:rpc p) :click {:target target}))
(defn fill [^Playwright p target text] (rpc/call (:rpc p) :fill {:target target :text text}))
(defn type-text [^Playwright p target text] (rpc/call (:rpc p) :type {:target target :text text}))
(defn press [^Playwright p target key] (rpc/call (:rpc p) :press {:target target :key key}))
(defn screenshot [^Playwright p path] (rpc/call (:rpc p) :screenshot {:path path}))
(defn close [^Playwright p] (rpc/close (:rpc p)))
