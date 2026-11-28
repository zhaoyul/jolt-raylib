(ns lesson.runtime-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.runtime :as sut]
            [raylib.ffi :as rl]))

(deftest default-spec
  (let [s (sut/spec :no-such-lesson-for-test)]
    (is (= 800 (:width s)))
    (is (= 450 (:height s)))
    (is (= 60 (:fps s)))
    (is (= rl/RAYWHITE (:background s)))
    (is (nil? (:initial-state s)))
    (is (nil? (:footer s)))
    (is (= :lesson.runtime/no-resource ((:setup s))))
    (is (nil? ((:teardown s) :anything)))))

(deftest registry-and-overrides
  (let [id :runtime-test-lesson
        custom {:title "test" :width 640 :initial-state {:n 1}
                :update (fn [s _] (update s :n inc))}]
    (try
      (sut/register! id custom)
      (let [s (sut/spec id)]
        (is (= 640 (:width s)))
        (is (= 450 (:height s)))
        (is (= "test" (:title s)))
        (is (= {:n 2} ((:update s) {:n 1} 0.016)))
        (is (contains? @sut/specs id)))
      (finally
        (swap! sut/specs dissoc id)))))

(deftest status-is-non-blocking
  (testing "status is a plain map snapshot, never a deref of the game thread"
    (let [st (sut/status)]
      (is (contains? st :lesson))
      (is (contains? st :running))
      (is (contains? st :state))
      (is (or (true? (:running st)) (false? (:running st)))))))

(deftest status-reports-frame-errors
  (let [boom (try (throw (ex-info "boom" {})) (catch Throwable t t))]
    (try
      (reset! sut/last-error boom)
      (is (= "boom" (:error (sut/status))))
      (finally
        (reset! sut/last-error nil)))))
