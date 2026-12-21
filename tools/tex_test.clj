(ns tex-test
  (:require [glimmer-cui.headless :as h]
            [jolt.hyperjay.cui :as c]
            [cui.raw :as raw]
            [jolt.ffi :as ffi]))

(defn- draw [ui]
  (let [ba (byte-array 40000)]
    (java.util.Arrays/fill ba (byte 255))
    (let [ptr (ffi/alloc 40000)
          opts (ffi/alloc (ffi/sizeof :cui_image_opts))]
      (ffi/write-array ptr ba)
      (ffi/write-field opts :cui_image_opts [:width :kind] 0)
      (ffi/write-field opts :cui_image_opts [:width :value] 200.0)
      (ffi/write-field opts :cui_image_opts [:height :kind] 0)
      (ffi/write-field opts :cui_image_opts [:height :value] 200.0)
      (let [t (raw/cui_image_create ui 200 200 ptr)]
        (when-not (ffi/null? t)
          (raw/cui_image_ex ui t opts)
          (raw/cui_image_destroy ui t)))
      (ffi/free ptr))))

(defn -main [& _]
  (c/install!)
  (let [s (h/open {:width 400 :height 300 :theme :dark})]
    (h/mount! s [:box {:width 400 :height 300} [:cui/immediate {:render draw}]])
    (h/frame! s)
    (h/screenshot! s "/tmp/tex.png")
    (prn :ok)))
