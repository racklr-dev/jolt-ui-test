;; hello.tui — the shared counter through glimmer-tui on a pty.
(ns hello.tui
  "Hello-world counter as a glimmer-tui app. jolt examples/hello/tui.clj"
  (:require [hello.app :as app]
            [glimmer.core :as ui]
            [glimmer-tui.core :as tui]))

(defn -main [& _] (ui/run (app/counter-component)))

(-main)
