(ns lesson.catalog-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.catalog :as catalog]
            [lesson.demos :as demos]
            [lesson.showcase :as showcase]))

(deftest generated-catalogue
  (testing "the vendored example tree is indexed once per demo"
    (is (= 217 (count demos/demos)))
    (is (= 217 (count (demos/names))))
    (is (= (count demos/demos)
           (reduce + (map count (vals (demos/by-category)))))))
  (testing "source lookup is pure and case-sensitive"
    (is (= ["shapes/shapes_basic_shapes"]
           (mapv :source (demos/find-source "shapes_basic_shapes"))))
    (is (empty? (demos/find-source "no_such_demo")))))

(deftest coverage-report
  (testing "the join is driven by :source strings"
    (let [report (catalog/coverage
                  {:fake [{:source "shapes/shapes_basic_shapes"}
                          {:source "shapes/shapes_dashed_line"}
                          {:source "not/an/upstream/demo"}]})]
      (is (= 217 (:total report)))
      (is (= 2 (:ported report)))
      (is (= 3 (:scenes report)))
      (is (= ["not/an/upstream/demo"] (:unknown report)))
      (is (= [2 41] (:shapes (:by-category report))))
      (is (= [0 11] (:audio (:by-category report))))))
  (testing "fidelity counts scenes and distinct sources independently"
    (let [report (catalog/coverage
                  {:a [{:source "shapes/shapes_basic_shapes" :fidelity :sketch}
                       {:source "shapes/shapes_basic_shapes" :fidelity :full}]
                   :b [{:source "shapes/shapes_dashed_line"}]})]
      (is (= {:sketch 1 :representative 1 :full 1} (:fidelity report)))
      (is (= {:sketch 0 :representative 1 :full 1} (:ported-fidelity report)))))
  (testing "all eight showcase namespaces register nine switchable scenes"
    (let [ids (catalog/load-showcases!)]
      (is (= [:l13 :l14 :l15 :l16 :l17 :l18 :l19 :l20] ids))
      (doseq [id ids]
        (is (= 9 (count (showcase/scenes id))) (str id " scene count")))
      (let [{:keys [ported scenes total unknown fidelity ported-fidelity]}
            (catalog/report!)]
        (is (= 217 total))
        (is (= 72 scenes))
        (is (< 60 ported total))
        (is (empty? unknown))
        (is (= {:sketch 0 :representative 69 :full 3} fidelity))
        (is (= {:sketch 0 :representative 65 :full 3} ported-fidelity))))))
