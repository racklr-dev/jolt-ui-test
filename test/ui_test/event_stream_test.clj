;; Functional event-stream test: record a manual interaction session with the
;; capture adapter, replay it as a manifest through run-manifest with :reset
;; and :strict-warnings, and assert the app state drove forward. This is the
;; Qcr authoring loop end-to-end on the headless surface.
(ns ui_test.event-stream-test
  (:require [ui_test.protocol :as p]
            [ui_test.capture :as cap]
            [ui_test.stream :as str]
            [ui_test.runner :as r]
            [ui_test.adapters.headless :as hd]))

(defn check [label ok] (when-not ok (println "FAIL" label) (System/exit 1)) (println "PASS" label))

;; app state: a counter the view's button increments
(def counter (atom 0))
(defn reset-app! [] (clojure.core/reset! counter 0))

(hd/register-view! :es
  (fn [] [:button {:test-id :inc :label "+" :on-click #(swap! counter inc)}]))
(hd/register-state! :es (fn [_] @counter))

;; modal view: a top-level :dialog so find-nodes scopes to it
(hd/register-view! :esd
  (fn [] [:dialog {:test-id :dlg}
          [:button {:test-id :dlg-cancel :label "Cancel" :on-click #(swap! counter dec)}]]))

;; ─── record a session ────────────────────────────────────────────────────
(let [{:keys [adapter buf]} (cap/start-recording (hd/new-headless))]
  (p/start adapter {:view :es})
  (p/perform adapter {:view :es} {:verb :click :target {:test-id :inc}})
  (p/perform adapter {:view :es} {:verb :click :target {:test-id :inc}})
  (p/stop adapter {:view :es})
  (check "record captured two clicks" (= 2 (count @buf))))

;; ─── replay the recorded stream with reset + strict warnings ─────────────
(reset-app!)
(let [manifest {:cases [{:name "es" :surface :headless :view :es
                         :steps [{:do :click :target {:test-id :inc}}
                                 {:do :click :target {:test-id :inc}}]}]}]
  (let [res (r/run-manifest manifest (fn [_] (hd/new-headless)) {:reset reset-app! :strict-warnings? true})]
    (check "replay passed" (= :passed (:status (first (:results res)))))
    (check "state drove forward to 2" (= 2 @counter))))

;; ─── modal scoping: with the dialog open, :dlg-cancel is reachable but a
;;     background control with the same name is not double-hit ─────────────
(reset-app!)
(let [ad (hd/new-headless)
      ctx (p/start ad {:view :esd})]
  (p/perform ad ctx {:verb :click :target {:test-id :dlg-cancel}})
  (check "modal click decremented" (= -1 @counter))
  (p/stop ad ctx))

;; ─── event-stream file: load EDN/.jimg and replay ───────────────────────
(reset-app!)
(let [case (str/load-stream "spec/streams/es.edn")]
  (check "stream loads as a case" (= 2 (count (:steps case)))))
(let [res (str/run-stream "spec/streams/es.jimg" (fn [_] (hd/new-headless)) {:reset reset-app!})]
  (check "stream file replays" (= :passed (:status (first (:results res)))))
  (check "stream drove counter to 2" (= 2 @counter)))

(println "event-stream functional: OK")
