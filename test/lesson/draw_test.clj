(ns lesson.draw-test
  (:require [clojure.test :refer [deftest is testing]]
            [jolt.ffi :as ffi]
            [lesson.draw :as sut]
            [raylib.ffi :as rl]))

(defn- close?
  [expected actual]
  (< (Math/abs (- (double expected) (double actual))) 1e-6))

(deftest struct-writers
  (testing "Vector2 fields are written as C floats"
    (let [p (ffi/alloc rl/vector2-layout)]
      (try
        (sut/write-v2! p 1 2)
        (is (close? 1.0 (ffi/read-field p rl/vector2-layout :x)))
        (is (close? 2.0 (ffi/read-field p rl/vector2-layout :y)))
        (finally (ffi/free p)))))
  (testing "Vector3 fields are written as C floats"
    (let [p (ffi/alloc rl/vector3-layout)]
      (try
        (sut/write-v3! p 1 2 3)
        (is (close? 3.0 (ffi/read-field p rl/vector3-layout :z)))
        (finally (ffi/free p)))))
  (testing "Rectangle fields use width/height names"
    (let [p (ffi/alloc rl/rectangle-layout)]
      (try
        (sut/write-rect! p 4 5 6 7)
        (is (close? 6.0 (ffi/read-field p rl/rectangle-layout :width)))
        (is (close? 7.0 (ffi/read-field p rl/rectangle-layout :height)))
        (finally (ffi/free p)))))
  (testing "Camera3D writes nested position/target/up fields"
    (let [p (ffi/alloc rl/camera3d-layout)]
      (try
        (sut/write-camera! p [1 2 3] [4 5 6] [0 1 0] 60.0 rl/CAMERA-PERSPECTIVE)
        (is (close? 3.0 (ffi/read-field p rl/camera3d-layout [:position :z])))
        (is (close? 5.0 (ffi/read-field p rl/camera3d-layout [:target :y])))
        (is (close? 1.0 (ffi/read-field p rl/camera3d-layout [:up :y])))
        (is (close? 60.0 (ffi/read-field p rl/camera3d-layout :fovy)))
        (is (= rl/CAMERA-PERSPECTIVE (ffi/read-field p rl/camera3d-layout :projection)))
        (finally (ffi/free p)))))
  (testing "Texture2D descriptors fill in mipmap and format defaults"
    (let [p (ffi/alloc rl/texture-layout)]
      (try
        (sut/write-texture! p {:id 7 :width 8 :height 9})
        (is (= 7 (ffi/read-field p rl/texture-layout :id)))
        (is (= 8 (ffi/read-field p rl/texture-layout :width)))
        (is (= 9 (ffi/read-field p rl/texture-layout :height)))
        (is (= 1 (ffi/read-field p rl/texture-layout :mipmaps)))
        (is (= rl/PIXELFORMAT-R8G8B8A8 (ffi/read-field p rl/texture-layout :format)))
        (finally (ffi/free p))))))

(deftest let-style-macros
  (is (= [1.0 2.0]
         [(sut/with-v2 [p [1 2]]
            (ffi/read-field p rl/vector2-layout :x))
          (sut/with-v2 [p [1 2]]
            (ffi/read-field p rl/vector2-layout :y))]))
  (is (= 3.0
         (sut/with-v3 [p [1 2 3]]
           (ffi/read-field p rl/vector3-layout :z))))
  (is (= 6.0
         (sut/with-rect [r [4 5 6 7]]
           (ffi/read-field r rl/rectangle-layout :width)))))

(deftest spline-guard
  (testing "a spline needs at least two points; one point is a harmless no-op"
    (is (nil? (sut/draw-spline! :catmull-rom [[1 2]] 2.0 rl/WHITE)))))
