(ns lesson.models-test
  (:require [clojure.test :refer [deftest is testing]]
            [l12-models :as gallery]
            [lesson.models :as sut]))

(deftest registry-is-complete
  (is (= [:bird-ball :bird-gull :tank-simple :tank-detail] (sut/model-names)))
  (doseq [name (sut/model-names)]
    (testing (str name " resolves to a function")
      (is (fn? (get sut/models name))))))

(deftest tilt-follows-vertical-speed
  (is (= 0.0 (sut/tilt-deg 0)))
  (is (neg? (sut/tilt-deg -330.0)))   ; flap: nose up
  (is (pos? (sut/tilt-deg 400.0)))    ; falling: nose down
  (is (<= (Math/abs (sut/tilt-deg -9999.0)) 40.0))
  (is (<= (sut/tilt-deg 9999.0) 48.0)))

(deftest gull-wing-angle-is-pure
  (is (< (Math/abs (sut/gull-wing-angle 0.0)) 1e-9))
  (is (> (sut/gull-wing-angle 0.114) 35.0))
  (is (< (sut/gull-wing-angle 0.341) -35.0))
  (testing "same input, same output"
    (is (= (sut/gull-wing-angle 0.23) (sut/gull-wing-angle 0.23))))
  (testing "one beat later repeats the pose"
    (let [beat (/ 1.0 2.2)]
      (is (< (Math/abs (- (sut/gull-wing-angle 0.12)
                          (sut/gull-wing-angle (+ 0.12 beat))))
             1e-6)))))

(deftest gallery-selection-is-pure
  (is (= :bird-ball (gallery/selected-bird gallery/initial-state)))
  (is (= :tank-detail (gallery/selected-tank gallery/initial-state)))
  (is (= :bird-gull (gallery/selected-bird {:bird-choice 2})))
  (is (= :tank-simple (gallery/selected-tank {:tank-choice 3}))))

(deftest unknown-model-fails-loudly
  (let [message (try
                  (sut/draw! :bird-dragon {})
                  nil
                  (catch Throwable t (.getMessage t)))]
    (is (some? message))
    (is (.contains message "Unknown model"))))
