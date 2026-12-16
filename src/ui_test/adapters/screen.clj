;; Terminal screen model: a char grid plus cursor, fed by an ANSI-aware
;; parser. Supports the subset TUIs actually use: CR/LF/BS, CSI cursor
;; movement (A-D, G, H/f), ED (J) and EL (K), and printable chars with
;; auto-wrap. SGR and friends are consumed and ignored (no colors in v1).
(ns ui_test.adapters.screen
  "Terminal screen model: a char grid plus cursor, fed by an ANSI-aware parser.
Supports the subset TUIs use: CR/LF/BS, CSI cursor movement (A-D, G, H/f), ED
(J) and EL (K), and printable chars with auto-wrap. SGR is consumed and
ignored (no colors in v1).")

(defn new-screen
  "Fresh rows x cols screen of spaces, cursor at 0,0."
  [rows cols]
  {:grid (vec (repeat rows (vec (repeat cols \space))))
   :row 0 :col 0 :rows rows :cols cols})

(defn- print-char!
  [s ch]
  (let [{:keys [grid row col rows cols]} s
        g (transient grid)]
    (when (and (<= 0 row) (< row rows) (<= 0 col) (< col cols))
      (assoc! g row (assoc (nth grid row) col ch)))
    (let [s2 (assoc s :grid (persistent! g))]
      (if (>= (inc col) cols)
        (-> s2 (assoc :row (min (inc row) (dec rows)) :col 0))
        (assoc s2 :col (inc col))))))

(defn- csi!
  "Apply one CSI sequence (params vec, final char). Returns updated screen."
  [s params final]
  (let [[p1] params
        n (if (pos? (or p1 0)) p1 1)]
    (case final
      \H (assoc s :row (min (dec (or p1 1)) (dec (:rows s)))
                  :col (min (dec (or p1 1)) (dec (:cols s))))
      \f (assoc s :row (min (dec (or p1 1)) (dec (:rows s)))
                  :col (min (dec (or p1 1)) (dec (:cols s))))
      \A (update s :row #(max 0 (- % n)))
      \B (update s :row #(min (dec (:rows s)) (+ % n)))
      \C (update s :col #(min (dec (:cols s)) (+ % n)))
      \D (update s :col #(max 0 (- % n)))
      \G (assoc s :col (min (dec (or p1 0)) (dec (:cols s))))
      \J (let [g (transient (:grid s))]
            (cond
              (= p1 1) (dotimes [r (inc (:row s))] (assoc! g r (vec (repeat (:cols s) \space))))
              (= p1 2) (dotimes [r (:rows s)] (assoc! g r (vec (repeat (:cols s) \space))))
              :else (dotimes [r (inc (:row s))] (assoc! g r (vec (repeat (:cols s) \space)))))
            (-> s (assoc :grid (persistent! g))))
      \K (let [g (transient (:grid s))]
            (assoc! g (:row s)
                    (vec (concat (take (:col s) (nth (:grid s) (:row s)))
                                 (repeat (- (:cols s) (:col s)) \space))))
            (-> s (assoc :grid (persistent! g))))
      s)))

(defn feed!
  "Feed text into the screen; returns the updated screen map."
  [s text]
  (loop [s s i 0]
    (if (>= i (count text))
      s
      (let [ch (nth text i)]
        (cond
          (= ch \space) (recur (print-char! s ch) (inc i))
          (= ch \newline) (recur (-> s (assoc :row (min (inc (:row s)) (dec (:rows s))) :col 0)) (inc i))
          (= ch \return) (recur (assoc s :col 0) (inc i))
          (= ch \backspace) (recur (update s :col #(max 0 (dec %))) (inc i))
          (= ch \u001b)
          (let [j (inc i)]
            (cond
              (>= j (count text)) s
              (= (nth text j) \[)
              (let [k (loop [m (inc j)]
                        (if (and (< m (count text))
                                 (not (Character/isLetter (nth text m))))
                          (recur (inc m))
                          m))
                    final (when (< k (count text)) (nth text k))
                    params (keep (fn [t] (try (parse-long t) (catch Throwable _ nil)))
                                 (filter seq
                                         (clojure.string/split
                                          (subs text (inc j) (or k (count text))) #";")))]
                (recur (csi! s params final) (if k (inc k) (count text))))
              ;; OSC (ESC ] ... BEL or ESC \): skip the whole string, draw nothing.
              (= (nth text j) \])
              (let [k (loop [m (inc j)]
                        (if (and (< m (count text))
                                 (not (or (= (nth text m) \a) (= (nth text m) \7))))
                          (recur (inc m))
                          m))]
                (recur s (if (< k (count text)) (inc k) (count text))))
              :else (recur s (inc j))))
          :else (recur (print-char! s ch) (inc i)))))))

(defn line
  "Row n of the screen as a string."
  [s n]
  (apply str (nth (:grid s) n "")))

(defn cell
  "Char at row,col."
  [s r c]
  (nth (nth (:grid s) r "") c nil))

(defn region-text
  "Text of the [x y w h] region, rows padded with spaces."
  [s x y w h]
  (apply str
         (for [row (range y (+ y h))]
           (let [ln (nth (:grid s) row "")]
             (apply str (map #(nth ln % \space) (range x (+ x w))))))))

(defn snapshot
  "All rows as strings."
  [s]
  (map (fn [r] (apply str r)) (:grid s)))
