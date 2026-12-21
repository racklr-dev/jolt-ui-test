(require (quote ui_test.adapters.screen))
(let [s0 (ui_test.adapters.screen/new-screen 48 120)
      e (char 27)]
  (println :ed (try (ui_test.adapters.screen/feed! s0 (str e "[2J")) :ok (catch Throwable t (.getName (.getClass t)))))
  (println :osc (try (ui_test.adapters.screen/feed! s0 (str e "]0;" (char 9679) " f")) :ok (catch Throwable t (.getName (.getClass t)))))
  (println :both (try (ui_test.adapters.screen/feed! s0 (str e "[2J" e "]0;")) :ok (catch Throwable t (.getName (.getClass t))))))
