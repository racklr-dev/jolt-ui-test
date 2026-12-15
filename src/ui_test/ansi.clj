;; ANSI escape handling: strip-ansi removes CSI/OSC/charset sequences so
;; stdout reads and golden tests see plain text. Stripping is on by default;
;; adapters expose raw bytes when ctx :raw-stdout is true.
(ns ui_test.ansi
  "ANSI escape handling: strip-ansi removes CSI/OSC/charset sequences so stdout
reads and golden tests see plain text. Stripping is on by default; adapters
expose raw bytes when ctx :raw-stdout is true.")

(def ^:private seq-re
  #"\u001b\[[0-9;?]*[ -/]*[@-~]|\u001b\][^\u0007\u001b]*(\u0007|\u001b\\)|\u001b[@-Z\\-_]")

(defn strip-ansi
  "Remove ANSI escape sequences from s."
  [s]
  (clojure.string/replace s seq-re ""))
