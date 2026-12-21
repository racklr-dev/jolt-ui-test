;; ui_test.libpqq-parity-spec — writ laws over the libpqq-parity mechanisms
;; added to jolt-ui-test (capture, named registry, golden log). These are the
;; @covered-by-writ laws the spec/libpqq-parity.feature scenarios name.
(ns ui_test.libpqq-parity-spec
  (:require [writ.spec :refer [spec ann law graph refine]]
            [ui_test.plan :as plan]
            [ui_test.trace :as tr]
            [ui_test.capture :as cap]))

(spec ui_test.libpqq-parity {:require :tested})

(ann duplicate-test-ids [(Vec Any) -> (Vec Keyword)])
(ann strip-timestamps [String -> String])
(ann recorded-manifest [(Atom Vector) -> (Map Keyword Any)])

;; ─── named registry: duplicate :test-id is fatal ────────────────────────
(law dup-ids-are-exactly-duplicates (forall [tree (Vec Any)]
  (every? #(> (count (filter #{%} (keep (fn [n] (:test-id (when (and (vector? n) (map? (second n))) (second n))) tree)))) 1)
          (plan/duplicate-test-ids tree))))

(law dup-ids-unique-tree-empty (forall [tree (Vec Any)]
  (let [ids (keep (fn [n] (when (and (vector? n) (map? (second n))) (:test-id (second n)))) tree)]
    (or (empty? (plan/duplicate-test-ids tree))
        (some #(> (count (filter #{%} ids)) 1) (plan/duplicate-test-ids tree))))))

(law dup-ids-detects-known-dup (forall []
  (= [:a] (plan/duplicate-test-ids [:div {:test-id :a} [:b {:test-id :a}] [:c {:test-id :b}]]))))

;; ─── golden log: strip leading millis, idempotent ───────────────────────
(law strip-removes-leading-millis (forall [s String]
  (every? #(not (re-find #"^\d" %)) (remove clojure.string/blank? (clojure.string/split (tr/strip-timestamps s) #"\n")))))

(law strip-idempotent (forall [s String]
  (= (tr/strip-timestamps (tr/strip-timestamps s)) (tr/strip-timestamps s))))

;; ─── capture: manifest mirrors the buffer, defaults apply ───────────────
(law manifest-steps-eq-buffer (forall [ops (Vec (Map Keyword Any))]
  (= (vec ops) (:steps (first (:cases (cap/recorded-manifest (atom ops))))))))

(law manifest-defaults-name-surface (forall [ops (Vec (Map Keyword Any))]
  (let [m (cap/recorded-manifest (atom ops))]
    (= "recorded" (:name (first (:cases m)))))))
