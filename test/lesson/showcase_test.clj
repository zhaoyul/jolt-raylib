(ns lesson.showcase-test
  (:require [clojure.test :refer [deftest is testing]]
             [lesson.runtime :as rt]
             [lesson.showcase :as sut]))

(def scenes
  [{:name "a" :params {:count 1}}
   {:name "b" :params {:count 2}}
   {:name "c" :params {:count 3}}
   {:name "d"}
   {:name "e"}
   {:name "f"}
   {:name "g"}
   {:name "h"}
   {:name "i"}
   {:name "j"}
   {:name "k"}
   {:name "l"}])

(defn- key-set
  [& codes]
  (set codes))

(defn- close?
  [expected actual]
  (< (Math/abs (- (double expected) (double actual))) 1e-6))

 (deftest param-hud
  (testing "empty params still advertise the REPL helper"
    (is (.contains (sut/format-params {}) "none"))
    (is (.contains (sut/format-params nil) "sc/params!")))
  (testing "scalars print, collections collapse to a count"
    (is (.contains (sut/format-params {:count 3}) "count=3"))
    (is (.contains (sut/format-params {:particles [1 2 3 4]}) "[4]"))
    (is (.contains (sut/param-preview {:a 1}) "{...}"))))

(deftest index-helpers
  (testing "select clamps into the available range"
    (is (= 0 (sut/select -3 3)))
    (is (= 2 (sut/select 9 3)))
    (is (= 0 (sut/select 5 0))))
  (is (= {:scene 0 :t 0.0 :params {:count 1}} (sut/initial-state scenes)))
  (is (= "a" (:name (sut/scene-at scenes {:scene -1}))))
  (is (= "l" (:name (sut/scene-at scenes {:scene 99})))))

(deftest pure-stepping
  (testing "digits pick scenes and load that scene's params"
    (let [state (sut/step scenes {:scene 0 :t 0.0 :params {}} 0.1 (key-set 50))]
      (is (= 1 (:scene state)))
      (is (= {:count 2} (:params state)))
      (is (close? 0.1 (:t state)))))
  (testing "0, - and = reach scenes 10, 11 and 12"
    (doseq [[code idx] [[48 9] [45 10] [61 11]]]
      (let [state (sut/step scenes {:scene 0 :t 0.0} 0.0 (key-set code))]
        (is (= idx (:scene state))))))
  (testing "[ and ] step through the scenes, clamped at both ends"
    (let [prev (sut/step scenes {:scene 0 :t 0.0} 0.0 (key-set 91))
          next (sut/step scenes {:scene 11 :t 0.0} 0.0 (key-set 93))]
      (is (= 0 (:scene prev)))
      (is (= 11 (:scene next)))))
  (testing "the selected scene's update hook receives dt"
    (let [with-update (assoc scenes 0 {:name "updating"
                                       :update (fn [s dt] (assoc s :dt dt))})
          state (sut/step with-update {:scene 0 :t 0.0 :params {}} 0.25 (key-set))]
      (is (close? 0.25 (:dt state))))))

(deftest registry-helpers
  (testing "register! and scenes round-trip a scene vector"
    (let [id :test-showcase-registry]
      (is (= id (sut/register! id scenes)))
      (is (= scenes (sut/scenes id))))))

(deftest repl-help-describes-the-current-scene
  (let [id :test-showcase-help
        ss [{:name "one" :source "shapes/shapes_basic_shapes"
             :fidelity :full :params {:count 1}}]
        old-id @rt/current-id
        old-state @rt/state]
    (try
      (sut/register! id ss)
      (reset! rt/current-id id)
      (reset! rt/state (sut/initial-state ss))
      (let [data (sut/help-data)]
        (is (= id (:lesson data)))
        (is (= 0 (:scene data)))
        (is (= "one" (:name data)))
        (is (= "shapes/shapes_basic_shapes" (:source data)))
        (is (= :full (:fidelity data)))
        (is (= {:count 1} (:params data)))
        (is (some #(.contains % "fullscreen") (:keys data))))
      (with-redefs [clojure.core/println (fn [& _] nil)]
        (is (= id (:lesson (sut/help!)))))
      (finally
        (reset! rt/current-id old-id)
        (reset! rt/state old-state)))))
