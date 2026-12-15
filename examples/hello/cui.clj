;; hello.cui — the shared counter as a plain line-oriented pty program: no
;; curses, no glimmer, just the same three lines and stdin commands, so the
;; rendered text matches the other surfaces exactly.
(ns hello.cui
  "Hello-world counter on a plain pty. Reads +1/-1/reset/quit lines from stdin."
  (:require [hello.app :as app]))

(defn -main [& _]
  (loop [n 0]
    (println app/hello-text)
    (println (app/count-text n))
    (flush)
    (when-let [line (read-line)]
      (case (clojure.string/trim line)
        "+1"  (recur (inc n))
        "-1"  (recur (dec n))
        "reset" (recur 0)
        "quit" nil
        (recur n)))))

(-main)
