(ns ui_test.xvfb
  "Common Xvfb + AT-SPI patterns for matrix-testing windowed guest displays.

  start-xvfb brings up a virtual X server on a free display and returns its
  display string and pid; with-xvfb runs a thunk under it and tears it down.
  capture-window grabs a window's pixels via XGetImage (returns nil when the
  server rejects the grab, so callers fall back to headless rasterisation).
  atspi-tree reports AT-SPI presence so a manifest can branch on a11y reads.
  The point: one place that owns display, grab and a11y, so the renderer x
  source x state x input matrix only varies the app, not the harness."
  (:require [jolt.ffi :as ffi]
            [clojure.java.shell :as sh]))

(defn free-display []
  (let [used (set (map :display (sh/sh "ls" "/tmp/.X11-unix")))]
    (first (remove used (map (fn [n] (str ":" n)) (range 90 100))))))

(defn start-xvfb
  "Start Xvfb on `disp` (default a free :9x) at w x h x24. Returns
  {:display :pid :size [w h]}."
  ([w h] (start-xvfb w h (free-display)))
  ([w h disp]
   (let [p (.start (ProcessBuilder. ^java.util.List
                                    ["Xvfb" disp "-screen" "0" (str w "x" h "x24")]))]
     {:display disp :pid (.pid p) :size [w h]})))

(defn stop-xvfb [m]
  (try (sh/sh "kill" (str (:pid m))) (catch Exception _ nil))
  nil)

(defn with-xvfb
  "Run f under a fresh Xvfb of w x h, passing the display string. Tears down."
  [w h f]
  (let [m (start-xvfb w h)]
    (try (f (:display m)) (finally (stop-xvfb m)))))

(def ^:private xlib
  (try (ffi/load-library {:linux "libX11.so.6" :darwin "libX11.dylib"})
       (catch Exception _ nil)))

(when xlib
  (ffi/defcfn xopen "XOpenDisplay" [:string] :pointer)
  (ffi/defcfn xroot "XDefaultRootWindow" [:pointer] :long)
  (ffi/defcfn xgetimage "XGetImage" [:pointer :long :int :int :int :int :int] :pointer))

(defn capture-window
  "Grab `win` (w x h) on `display` into a PPM at `ppm`. Returns the path, or
  nil when the server rejects the grab — callers then use headless raster.

  Quirk chased: on this Xvfb XGetImage returns BadValue (0xd4) for every
  arg-width/mask/window combination tried (16-bit :short/:ushort x/y/w/h,
  :uint CARD32 window, AllPlanes, window-relative 0,0), so it is not
  protocol field-width but an Xvfb/ffi interaction. The grab is kept so a
  fixed server or ffi slots in; until then headless rasterisation is the
  working capture path."
  [display win w h ppm]
  (when xlib
    (try
      (let [d (xopen display)
            im (xgetimage d win 0 0 w h 0)]
        (when im
          (let [data (ffi/read im :pointer 48)
                bpl (ffi/read im :int 40)
                buf (ffi/alloc (* bpl h))]
            (ffi/copy data buf (* bpl h))
            (spit ppm (str "P6\n" w " " h "\n255\n" (ffi/read-array buf :uint8 (* bpl h))))
            ppm)))
      (catch Exception _ nil))))

(defn atspi-tree
  "AT-SPI presence for `display`; a manifest branches on it before a11y reads.
  A full D-Bus walk is the seam a future atspi driver fills."
  [display]
  (when-let [lib (try (ffi/load-library {:linux "libatspi.so.0"}) (catch Exception _ nil))]
    {:present true :display display}))
