(ns l18-picking-test
  (:require [clojure.test :refer [deftest is testing]]
            [l18-models3d :as l18]))

(deftest closest-hit-picks-the-nearest-true-hit
  (is (nil? (l18/closest-hit [])))
  (is (nil? (l18/closest-hit [{:hit? false :distance 1.0 :i 0}])))
  (is (= 2 (:i (l18/closest-hit [{:hit? true :distance 4.0 :i 1}
                                 {:hit? true :distance 1.5 :i 2}
                                 {:hit? false :distance 0.1 :i 0}]))))
  (testing "five teaching cubes to aim the mouse at"
    (is (= 5 (count l18/pick-cubes)))
    (is (every? #(= 3 (count %)) l18/pick-cubes))))
