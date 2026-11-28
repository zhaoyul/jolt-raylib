(ns lesson.registration-test
  "Registry smoke test: requiring every lesson must register a usable spec,
   and every generated REPL/CLI entry point must exist. No window is opened."
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.catalog :as catalog]
            [lesson.demos :as demos]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            l01-window l02-input l03-game l04-camera l05-sprites l06-sound
            l07-paint l08-snake l09-tetris l10-flappy l11-tanks l12-models
            l13-input l14-core l15-text l16-textures l17-shapes l18-models3d
            l19-shaders l20-audio))

(def lesson-pairs
  [[:l01 'l01-window]
   [:l02 'l02-input]
   [:l03 'l03-game]
   [:l04 'l04-camera]
   [:l05 'l05-sprites]
   [:l06 'l06-sound]
   [:l07 'l07-paint]
   [:l08 'l08-snake]
   [:l09 'l09-tetris]
   [:l10 'l10-flappy]
   [:l11 'l11-tanks]
   [:l12 'l12-models]
   [:l13 'l13-input]
   [:l14 'l14-core]
   [:l15 'l15-text]
   [:l16 'l16-textures]
   [:l17 'l17-shapes]
   [:l18 'l18-models3d]
   [:l19 'l19-shaders]
   [:l20 'l20-audio]])

(deftest all-lessons-register
  (testing "all twenty ids have complete, callable specs"
    (doseq [[id _] lesson-pairs]
      (let [s (rt/spec id)]
        (is (contains? @rt/specs id) (str id " registered"))
        (doseq [k [:title :width :height :fps :background :initial-state
                   :update :draw :setup :teardown]]
          (is (contains? s k) (str id " has " k)))
        (is (ifn? (:update s)) (str id " update is callable"))
        (is (ifn? (:draw s)) (str id " draw is callable"))
        (is (ifn? (:setup s)) (str id " setup is callable"))
        (is (ifn? (:teardown s)) (str id " teardown is callable")))))
  (testing "deflesson / defshowcase generated REPL and CLI entries"
    (doseq [[_ ns] lesson-pairs]
      (doseq [entry ["start!" "stop!" "-main"]]
        (let [v (resolve (symbol (name ns) entry))]
          (is (some? v) (str ns "/" entry " exists"))
          (when v
            (is (ifn? @v) (str ns "/" entry " is callable"))))))))

(deftest showcase-registry-integrity
  (testing "load-showcases! returns the eight ids in order"
    (is (= [:l13 :l14 :l15 :l16 :l17 :l18 :l19 :l20]
           (catalog/load-showcases!))))
  (testing "every registered scene has a name, known source and valid fidelity"
    (let [known (set (map :source demos/demos))]
      (doseq [id [:l13 :l14 :l15 :l16 :l17 :l18 :l19 :l20]]
        (let [ss (showcase/scenes id)]
          (is (vector? ss) (str id " scenes are a vector"))
          (is (= 9 (count ss)) (str id " scene count"))
          (doseq [scene ss]
            (is (string? (:name scene)) (str id " scene name"))
            (is (contains? known (:source scene)) (str id " scene source"))
            (is (contains? catalog/fidelity-rank (catalog/fidelity-of scene))
                (str id " scene fidelity"))))))))
