(ns lesson.helpers-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.gfx :as gfx]
            [lesson.sfx :as sfx]))

(deftest cell-rect-is-pure
  (is (= {:x 100 :y 60 :w 24 :h 24} (gfx/cell-rect 2 0 24 52 60)))
  (is (= {:x 52 :y 108 :w 24 :h 24} (gfx/cell-rect 0 2 24 52 60)))
  (testing "same input, same output"
    (is (= (gfx/cell-rect 3 4 32 10 20) (gfx/cell-rect 3 4 32 10 20)))))

(deftest tone-samples
  (testing "length and bounds"
    (let [s (sfx/tone-samples 440 0.05 :flat)]
      (is (= 2205 (alength s)))
      (is (<= (reduce max (seq s)) 30000))
      (is (>= (reduce min (seq s)) -30000))
      (is (not= 0 (aget s 40)))))
  (testing "pure and deterministic"
    (is (= (seq (sfx/tone-samples 660 0.01 :square))
           (seq (sfx/tone-samples 660 0.01 :square)))))
  (testing "sweep and square shapes differ"
    (let [flat (sfx/tone-samples 440 0.05 :flat)
          sweep (sfx/tone-samples 440 0.05 :up)
          square (sfx/tone-samples 440 0.05 :square)]
      (is (not= (seq flat) (seq sweep)))
      (is (not= (seq flat) (seq square))))))
