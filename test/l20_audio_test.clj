(ns l20-audio-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.catalog :as catalog]
            [lesson.demos :as demos]
            [l20-audio :as sut]))

(defn- close?
  [expected actual]
  (< (Math/abs (- (double expected) (double actual))) 1e-6))

(def base-env
  {:state :attack :value 0.0
   :attack 1.0 :decay 1.0 :sustain 0.5 :release 1.0})

(deftest adsr-state-machine
  (testing "attack ramps linearly"
    (let [next (sut/step-adsr base-env 0.01)]
      (is (= :attack (:state next)))
      (is (close? 0.01 (:value next)))))
  (testing "attack hands over to decay at full scale"
    (let [next (sut/step-adsr (assoc base-env :value 0.999) 0.01)]
      (is (= :decay (:state next)))
      (is (close? 1.0 (:value next)))))
  (testing "decay stops at the sustain level"
    (let [next (sut/step-adsr (assoc base-env :state :decay :value 0.51) 0.02)]
      (is (= :sustain (:state next)))
      (is (close? 0.5 (:value next)))))
  (testing "release drains from sustain and ends idle"
    (let [releasing (sut/step-adsr (assoc base-env :state :release :value 0.5) 0.1)
          ended (sut/step-adsr (assoc base-env :state :release :value 0.0011) 0.01)]
      (is (= :release (:state releasing)))
      (is (close? 0.45 (:value releasing)))
      (is (= :idle (:state ended)))
      (is (close? 0.0 (:value ended)))))
  (testing "idle and sustain hold their value"
    (is (= (assoc base-env :state :idle)
           (sut/step-adsr (assoc base-env :state :idle) 0.5)))
    (is (= 0.5 (:value (sut/step-adsr (assoc base-env :state :sustain :value 0.5) 0.5))))))

(deftest pure-visual-helpers
  (testing "mixed-processor distortion preserves sign"
    (is (close? -0.25 (sut/distort-sample -0.5 2.0)))
    (is (close? 0.25 (sut/distort-sample 0.5 2.0)))
    (is (close? -0.5 (sut/distort-sample -0.5 1.0))))
  (testing "envelope graph matches attack/decay/sustain/release"
    (let [p {:attack 1.0 :decay 1.0 :sustain 0.5 :release 1.0}]
      (is (close? 0.0 (sut/envelope-level p 0.0)))
      (is (close? 0.5 (sut/envelope-level p 0.5)))
      (is (close? 1.0 (sut/envelope-level p 1.0)))
      (is (close? 0.75 (sut/envelope-level p 1.5)))
      (is (close? 0.5 (sut/envelope-level p 2.1)))
      (is (close? 0.25 (sut/envelope-level p 2.9)))
      (is (close? 0.0 (sut/envelope-level p 3.5))))))

(deftest scene-registry-integrity
  (testing "nine scenes all point at a known upstream example"
    (is (= 9 (count sut/scenes)))
    (let [known (set (map :source demos/demos))]
      (doseq [scene sut/scenes]
        (is (contains? known (:source scene)) (str (:name scene) " source")))))
  (testing "the three upgraded scenes are labelled full, the rest representative"
    (is (= {:sketch 0 :representative 6 :full 3}
           (merge {:sketch 0 :representative 0 :full 0}
                  (frequencies (map catalog/fidelity-of sut/scenes)))))
    (is (= #{"audio/audio_amp_envelope"
             "audio/audio_mixed_processor"
             "audio/audio_spectrum_visualizer"}
           (into #{}
                 (comp (filter #(not= :representative (catalog/fidelity-of %)))
                       (map :source))
                 sut/scenes)))))
