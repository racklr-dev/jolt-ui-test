(require (quote ui_test.adapters.screen))
(let [s0 (ui_test.adapters.screen/new-screen 48 120)
      e (char 27)]
  (println :one (try (ui_test.adapters.screen/feed! s0 "j") :ok (catch Throwable t (.getName (.getClass t)))))
  (println :esc (try (ui_test.adapters.screen/feed! s0 (str e "[?1049h")) :ok (catch Throwable t (.getName (.getClass t)))))
  (println :cr (try (ui_test.adapters.screen/feed! s0 (char 13)) :ok (catch Throwable t (.getName (.getClass t)))))
  (println :br (try (ui_test.adapters.screen/feed! s0 (str e "(B")) :ok (catch Throwable t (.getName (.getClass t)))))
  (println :osc (try (ui_test.adapters.screen/feed! s0 (str e "]0;x" e "\\")) :ok (catch Throwable t (.getName (.getClass t)))))
  (println :q (try (ui_test.adapters.screen/feed! s0 (str e ">0q")) :ok (catch Throwable t (.getName (.getClass t))))))
