(ns hyperjay-bench
  "The hyperjay VM-manager flow as one pure fn: which screen follows which
  event, triangulated by tbd's @covered-by-writ hyperjay-bench tag.

  Screens: :fleet (VM list), :wizard (create), :detail (VM panel), :run
  (framebuffer). Events: :create, :select, :start, :back, :power."
  (:require [clojure.test :refer [deftest is]]))

(defn next-screen [screen event]
  (case screen
    :fleet  (case event :create :wizard :select :detail :start :run screen)
    :wizard (case event :back :fleet :start :run screen)
    :detail (case event :back :fleet :start :run screen)
    :run    (case event :back :detail :power :fleet screen)))

(deftest flow-transitions
  (is (= :wizard (next-screen :fleet :create)))
  (is (= :detail (next-screen :fleet :select)))
  (is (= :run    (next-screen :fleet :start)))
  (is (= :fleet  (next-screen :wizard :back)))
  (is (= :run    (next-screen :wizard :start)))
  (is (= :detail (next-screen :run :back)))
  (is (= :fleet  (next-screen :run :power)))
  (is (= :fleet  (next-screen :fleet :power))))
