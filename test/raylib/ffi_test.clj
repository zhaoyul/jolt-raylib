(ns raylib.ffi-test
  (:require [clojure.test :refer [deftest is testing]]
            [jolt.ffi :as ffi]
            [raylib.ffi :as sut]))

(deftest color-packing
  (testing "rgba matches the little-endian Color ABI"
    (is (= 67305985 (sut/rgba 1 2 3 4)))
    (is (= 4294967295 sut/WHITE))
    (is (= 0 sut/BLANK))
    (is (= (sut/rgba 245 245 245 255) sut/RAYWHITE))
    (is (= 4278190080 (sut/rgba 0 0 0 255)))))

(deftest struct-layouts
  (is (= 8 (ffi/layout-size sut/vector2-layout)))
  (is (= 16 (ffi/layout-size sut/rectangle-layout)))
  (is (= 20 (ffi/layout-size sut/texture-layout)))
  (is (= 24 (ffi/layout-size sut/camera2d-layout)))
  (is (= 24 (ffi/layout-size sut/wave-layout)))
  (is (= 40 (ffi/layout-size sut/sound-layout)))
  (is (= 32 (ffi/layout-size sut/audio-stream-layout)))
  (is (= 32 (ffi/field-offset sut/sound-layout :frame-count)))
  (is (= 24 (ffi/field-offset sut/sound-layout [:stream :channels])))
  (is (= 44 (ffi/layout-size sut/render-texture-layout)))
  (is (= 4 (ffi/field-offset sut/render-texture-layout [:texture :id])))
  (is (= 24 (ffi/field-offset sut/render-texture-layout [:depth :id])))
  (is (= 16 (ffi/field-offset sut/texture-layout :format)))
  (is (= 20 (ffi/field-offset sut/camera2d-layout :zoom)))
  (is (= 16 (ffi/field-offset sut/wave-layout :data)))
  (is (= 12 (ffi/layout-size sut/vector3-layout)))
  (is (= 44 (ffi/layout-size sut/camera3d-layout)))
  (is (= 24 (ffi/layout-size sut/ray-layout)))
  (is (= 24 (ffi/layout-size sut/bounding-box-layout)))
  (is (= 32 (ffi/layout-size sut/ray-collision-layout)))
  (is (= 4 (ffi/field-offset sut/ray-collision-layout :distance)))
  (is (= 8 (ffi/field-offset sut/ray-collision-layout [:point :x]))))

(deftest abi-flags
  (is (true? (ffi/stack-args-correct?)))
  (is (= 7 sut/PIXELFORMAT-R8G8B8A8))
  (is (= 0 sut/MOUSE-LEFT))
  (is (= 256 sut/KEY-ESCAPE)))

(deftest raylib-6-audio-api
  (testing "removed multi-sound API is gone; the mixed processor is bound"
    (is (nil? (resolve 'raylib.ffi/play-sound-multi)))
    (is (nil? (resolve 'raylib.ffi/stop-sound-multi)))
    (is (some? (resolve 'raylib.ffi/attach-audio-mixed-processor)))
    (is (some? (resolve 'raylib.ffi/detach-audio-mixed-processor))))
  (testing "float knobs have coercion wrappers"
    (doseq [sym ['raylib.ffi/set-sound-volume!
                 'raylib.ffi/set-sound-pitch!
                 'raylib.ffi/set-sound-pan!]]
      (is (some? (resolve sym)) (str sym " exists")))))
