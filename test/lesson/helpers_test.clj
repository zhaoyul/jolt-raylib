(ns lesson.helpers-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.gfx :as gfx]
            [lesson.sfx :as sfx]))

(deftest cell-rect-is-pure
  (is (= {:x 100 :y 60 :w 24 :h 24} (gfx/cell-rect 2 0 24 52 60)))
  (is (= {:x 52 :y 108 :w 24 :h 24} (gfx/cell-rect 0 2 24 52 60)))
  (testing "same input, same output"
    (is (= (gfx/cell-rect 3 4 32 10 20) (gfx/cell-rect 3 4 32 10 20)))))

(deftest rotate-point-is-pure
  (testing "0 degrees keeps local offsets, 90 degrees spins them"
    (is (= [5.0 6.0] (gfx/rotate-point 0.0 0.0 0.0 [5.0 6.0])))
    (let [[x y] (gfx/rotate-point 0.0 0.0 90.0 [10.0 0.0])]
      (is (< (Math/abs x) 1e-9))
      (is (< (Math/abs (- y 10.0)) 1e-9))))
  (testing "offset is added after rotation"
    (let [[x y] (gfx/rotate-point 100.0 200.0 90.0 [10.0 0.0])]
      (is (< (Math/abs (- x 100.0)) 1e-9))
      (is (< (Math/abs (- y 210.0)) 1e-9)))))

(deftest point-on-ray-is-pure
  (testing "0 degrees points right, 90 degrees points down"
    (let [[x1 y1] (gfx/point-on-ray 0.0 0.0 0.0 10.0)
          [x2 y2] (gfx/point-on-ray 0.0 0.0 90.0 10.0)]
      (is (< (Math/abs (- x1 10.0)) 1e-9))
      (is (< (Math/abs y1) 1e-9))
      (is (< (Math/abs x2) 1e-9))
      (is (< (Math/abs (- y2 10.0)) 1e-9))))
  (testing "same input, same output"
    (is (= (gfx/point-on-ray 5.0 6.0 45.0 20.0)
           (gfx/point-on-ray 5.0 6.0 45.0 20.0)))))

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
