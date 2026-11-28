(ns lesson.runtime-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.runtime :as sut]
            [lesson.viewport :as viewport]
            [raylib.ffi :as rl]))

(defn- close?
  [expected actual]
  (< (Math/abs (- (double expected) (double actual))) 1e-6))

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

(deftest f-key-toggles-fullscreen
  (let [toggles (atom 0)]
    (with-redefs [rl/is-key-pressed (fn [key]
                                      (is (= rl/KEY-F key))
                                      true)
                  rl/toggle-fullscreen #(swap! toggles inc)]
      (sut/handle-fullscreen-key!)
      (is (= 1 @toggles)))
    (with-redefs [rl/is-key-pressed (fn [_] false)
                  rl/toggle-fullscreen #(swap! toggles inc)]
      (sut/handle-fullscreen-key!)
      (is (= 1 @toggles)))))

(deftest every-lesson-frame-handles-f
  (let [toggles (atom 0)
        cfg {:background rl/RAYWHITE
             :update (fn [s _] s)
             :draw (fn [_] nil)
             :footer nil}]
    (with-redefs [rl/get-frame-time (fn [] 0.016)
                  rl/is-key-pressed (fn [_] true)
                  rl/toggle-fullscreen #(swap! toggles inc)
                  rl/begin-drawing (fn [] nil)
                  rl/clear-background (fn [_] nil)
                  rl/end-drawing (fn [] nil)]
      (@#'sut/frame! cfg)
      (is (= 1 @toggles)))))

(deftest footer-advertises-fullscreen-key
  (let [texts (atom [])]
    (with-redefs [rl/get-frame-time (fn [] 0.016)
                  rl/is-key-pressed (fn [_] false)
                  sut/draw-centered-text! (fn [text _ _ _] (swap! texts conj text))
                  rl/begin-drawing (fn [] nil)
                  rl/clear-background (fn [_] nil)
                  rl/end-drawing (fn [] nil)]
      (@#'sut/frame! {:background rl/RAYWHITE
                      :update (fn [s _] s)
                      :draw (fn [_] nil)
                      :footer "ESC: quit"})
      (is (= ["ESC: quit   F: fullscreen"] @texts)))))

(deftest viewport-fits-virtual-canvas-with-letterboxing
  (let [wide (viewport/compute 800 450 1920 1200)]
    (is (close? 2.4 (:scale wide)))
    (is (close? 0.0 (:offset-x wide)))
    (is (close? 60.0 (:offset-y wide))))
  (let [tall (viewport/compute 800 450 1024 768)]
    (is (close? 1.28 (:scale tall)))
    (is (close? 0.0 (:offset-x tall)))
    (is (close? 96.0 (:offset-y tall)))))

(deftest mouse-maps-back-to-virtual-pixels
  (let [old @viewport/view]
    (try
      (reset! viewport/view (viewport/compute 800 450 1024 768))
      (let [m (viewport/to-virtual 512 456)]
        (is (close? 400.0 (:x m)))
        (is (close? 281.25 (:y m))))
      (finally
        (reset! viewport/view old)))))

(deftest lessons-see-virtual-screen-size-while-fullscreen
  (let [seen (atom nil)]
    (with-redefs [rl/get-screen-width (fn [] 1920)
                  rl/get-screen-height (fn [] 1080)]
      (@#'sut/draw-virtual-frame!
       {:width 800 :height 450
        :draw (fn [_]
                (reset! seen [(rl/get-screen-width) (rl/get-screen-height)]))}
       nil))
    (is (= [800 450] @seen))))

(deftest frame-blits-render-target-to-the-window
  (let [calls (atom [])
        old-target @sut/render-target]
    (try
      (reset! sut/render-target 1)
      (with-redefs [rl/get-frame-time (fn [] 0.016)
                    rl/is-key-pressed (fn [_] false)
                    rl/get-screen-width (fn [] 1024)
                    rl/get-screen-height (fn [] 768)
                    rl/begin-drawing (fn [] (swap! calls conj :begin))
                    rl/end-drawing (fn [] (swap! calls conj :end))
                    rl/clear-background (fn [_] nil)
                    rl/begin-texture-mode (fn [_] (swap! calls conj :begin-texture))
                    rl/end-texture-mode (fn [] (swap! calls conj :end-texture))
                    sut/draw-scaled! (fn [& _] (swap! calls conj :blit))]
        (@#'sut/frame! {:width 800 :height 450
                        :background rl/RAYWHITE
                        :update (fn [s _] s)
                        :draw (fn [_] nil)
                        :footer nil})
        (is (= [:begin :begin-texture :end-texture :blit :end] @calls)))
      (finally
        (reset! sut/render-target old-target)))))
