(ns lesson.math-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.math :as sut]
            [raylib.ffi :as rl]))

(defn- close?
  [expected actual & [epsilon]]
  (< (Math/abs (- (double expected) (double actual)))
     (double (or epsilon 1e-6))))

(deftest scalar-helpers
  (testing "clamp and lerp stay inside their ranges"
    (is (= 0 (sut/clamp -1 0 10)))
    (is (= 10 (sut/clamp 11 0 10)))
    (is (= 5 (sut/clamp 5 0 10)))
    (is (close? 5.0 (sut/lerp 0 10 0.5)))
    (is (close? -10.0 (sut/lerp 0 10 -1))))
  (testing "fract, smoothstep and pingpong are deterministic"
    (is (close? 0.25 (sut/fract 1.25)))
    (is (close? 0.0 (sut/smoothstep 0 1 -1)))
    (is (close? 1.0 (sut/smoothstep 0 1 2)))
    (is (close? 0.5 (sut/smoothstep 0 1 0.5)))
    (is (= 0.0 (sut/pingpong 0 4)))
    (is (= 4.0 (sut/pingpong 4 4)))
    (is (= 2.0 (sut/pingpong 6 4)))))

(deftest easings
  (testing "every named curve has usable endpoints"
    (doseq [[name f] sut/easings]
      (is (close? 0.0 (f 0.0)) (str name " at 0"))
      (is (close? 1.0 (f 1.0)) (str name " at 1"))))
  (is (close? 0.5 (sut/ease-in-out-sine 0.5)))
  (is (> (sut/ease-out-back 0.7) 1.0) "back easing overshoots")
  (is (<= 0.0 (sut/ease-out-bounce 0.37) 1.0))
  (is (identical? identity (sut/easing :no-such-easing))))

(deftest colour-helpers
  (testing "packed raylib colours round-trip through unpack/pack"
    (is (= [255 255 255 255] (sut/unpack rl/WHITE)))
    (is (= [0 0 0 255] (sut/unpack rl/BLACK)))
    (is (= [1 2 3 4] (sut/unpack (sut/pack [1 2 3 4]))))
    (is (= rl/WHITE (sut/pack [300 300 300 300]))))
  (testing "alpha and blend are pure channel operations"
    (let [[r g b _] (sut/unpack rl/RED)]
      (is (= [r g b 127] (sut/unpack (sut/with-alpha rl/RED 0.5)))))
    (is (= [0 0 0 255] (sut/unpack (sut/mix rl/BLACK rl/WHITE 0.0))))
    (is (= [255 255 255 255] (sut/unpack (sut/mix rl/BLACK rl/WHITE 1.0)))))
  (testing "HSL primaries map to the expected raylib colours"
    (is (= [255 0 0 255] (sut/unpack (sut/hsl->rgba 0 1 0.5))))
    (is (= [0 255 0 255] (sut/unpack (sut/hsl->rgba 120 1 0.5))))
    (is (= [0 0 255 255] (sut/unpack (sut/hsl->rgba 240 1 0.5))))
    (is (= 4 (count (sut/unpack (sut/rainbow 0.5 1.0)))))))

(deftest vector-helpers
  (is (= [4.0 6.0] (sut/v+ [1 2] [3 4])))
  (is (= [-2.0 -2.0] (sut/v- [1 2] [3 4])))
  (is (= [2.0 4.0] (sut/v* [1 2] 2)))
  (is (close? 5.0 (sut/length [3 4])))
  (is (= [0.0 0.0] (sut/normalize [0 0])))
  (is (close? 1.0 (sut/length (sut/normalize [3 4]))))
  (is (close? 0.0 (first (sut/rot2 [1 0] 90))))
  (is (close? 1.0 (second (sut/rot2 [1 0] 90))))
  (is (close? 10.0 (first (sut/polar [0 0] 0 10))))
  (is (close? 0.0 (second (sut/polar [0 0] 0 10)))))

(deftest noise-and-particles
  (testing "hashes and value noise depend only on their inputs"
    (let [h (sut/hash2 3 7)]
      (is (= h (sut/hash2 3 7)))
      (is (<= 0.0 h 1.0)))
    (let [n (sut/value-noise 12.5 7.25 8.0)]
      (is (= n (sut/value-noise 12.5 7.25 8.0)))
      (is (<= 0.0 n 1.0))))
  (testing "particles age, bounce and fade without mutating their input"
    (let [p (sut/spawn-particle 9.5 5.0 10.0 0.0 1.0 rl/RED)
          [next] (sut/step-particles [p] 0.1 0.0 [10.0 10.0] 0.0)]
      (is (close? 10.0 (:x next)))
      (is (close? -10.0 (:vx next)))
      (is (close? 0.9 (:life next)))
      (is (= 229 (nth (sut/unpack (sut/particle-alpha next)) 3)))
      (is (empty? (sut/step-particles [p] 2.0 0.0 [10 10] 0.0)))
      (is (= [9.5 5.0 10.0] [(:x p) (:y p) (:vx p)])))))
