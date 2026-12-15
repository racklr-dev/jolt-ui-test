;; Live BUI e2e (T7.1): write a fixture page + a real EDN manifest, load
;; it through spec/prepare, run it through runner/run-manifest against the
;; BUI/playwright adapter, and assert every case passes. Green = exit 0.
(ns live.bui-e2e
  (:require [ui_test.adapters.bui.adapter :as bui]
            [ui_test.spec :as spec]
            [ui_test.runner :as runner]
            [clojure.java.io :as io]))

(defn check [label expected got]
  (when (not= expected got)
    (println "FAIL" label "expected" expected "got" got)
    (System/exit 1))
  (println "PASS" label))

(.mkdirs (io/file "target"))
(def html (io/file "target" "bui_e2e.html"))
(spit html "<!doctype html><title>e2e</title><input data-test-id=\"name\" value=\"\"><button data-test-id=\"go\" onclick=\"document.title=document.querySelector('[data-test-id=name]').value\">go</button>")
(def url (str "file://" (.getAbsolutePath html)))

(def manifest
  {:cases [{:name "bui-e2e" :surface :bui
            :steps [{:do :goto :url url}
                    {:do :fill :target {:test-id "name"} :text "hello"}
                    {:do :click :target {:test-id "go"}}
                    {:expect :visible :target {:test-id "go"}}
                    {:expect :value :target {:test-id "name"} :value "hello"}]}]})

(spit "target/bui_e2e.edn" (pr-str manifest))
(def m (spec/prepare "target/bui_e2e.edn"))
(def run (runner/run-manifest m (fn [_] (bui/new-bui))))
(check "cases" 1 (count (:results run)))
(check "status" :passed (:status (first (:results run))))
(check "no-failed" false (boolean (some #(= :failed (:status %)) (:results run))))
(println "live bui-e2e OK")
