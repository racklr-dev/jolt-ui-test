(require (quote ui_test.adapters.screen))
(let [txt (slurp "/tmp/out_full.txt")
      s0 (ui_test.adapters.screen/new-screen 48 120)]
  (loop [s s0 i 0]
    (when (< i (count txt))
      (let [r (try (ui_test.adapters.screen/feed! s (str (nth txt i)))
                   (catch Throwable t ::throw))]
        (if (= r ::throw)
          (println :at i :row (:row s) :col (:col s) :rows (:rows s) :cols (:cols s))
          (recur r (inc i))))))
  (println :done))
