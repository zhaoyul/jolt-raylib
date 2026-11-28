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
      (is (contains? st :paused))
      (is (contains? st :state))
      (is (or (true? (:running st)) (false? (:running st))))
      (is (or (true? (:paused st)) (false? (:paused st)))))))

(deftest status-reports-frame-errors
  (let [boom (try (throw (ex-info "boom" {})) (catch Throwable t t))]
    (try
      (reset! sut/last-error boom)
      (is (= "boom" (:error (sut/status))))
      (finally
        (reset! sut/last-error nil)))))

(deftest inspect-is-a-compact-snapshot
  (let [old-state @sut/state
        old-error @sut/last-error
        boom (try (throw (ex-info "boom" {})) (catch Throwable t t))]
    (try
      (reset! sut/state {:scene 3 :t 1.5 :x 9})
      (reset! sut/last-error boom)
      (let [snapshot (sut/inspect)]
        (is (= [:scene :t :x] (:state-keys snapshot)))
        (is (= 3 (:scene snapshot)))
        (is (close? 1.5 (:t snapshot)))
        (is (= "boom" (:error snapshot)))
        (is (not (contains? snapshot :state))))
      (finally
        (reset! sut/state old-state)
        (reset! sut/last-error old-error)))))

(deftest error-banner-shows-the-last-frame-error
  (let [texts (atom [])
        old-error @sut/last-error
        boom (try (throw (ex-info "canvas boom" {})) (catch Throwable t t))]
    (try
      (reset! sut/last-error boom)
      (with-redefs [rl/draw-rectangle (fn [& _] nil)
                    rl/draw-text (fn [text _x y _size _color]
                                   (swap! texts conj [text y]))]
        (sut/draw-error-banner! 800 450))
      (is (= 396 (second (first @texts))))
      (is (.contains (ffirst @texts) "canvas boom"))
      (finally
        (reset! sut/last-error old-error)))))

(deftest virtual-frame-draws-the-error-banner
  (let [calls (atom [])]
    (with-redefs [sut/draw-error-banner! (fn [& _] (swap! calls conj :error))
                  sut/draw-paused-banner! (fn [& _] nil)
                  sut/draw-centered-text! (fn [& _] nil)]
      (@#'sut/draw-virtual-frame!
       {:width 800 :height 450 :draw (fn [_] nil) :footer nil}
       {:scene 0 :t 0.0}))
    (is (= [:error] @calls))))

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

(deftest p-key-toggles-pause
  (let [old @sut/paused?]
    (try
      (reset! sut/paused? false)
      (with-redefs [rl/is-key-pressed (fn [key] (= rl/KEY-P key))]
        (sut/handle-pause-key!)
        (is (true? @sut/paused?))
        (sut/handle-pause-key!)
        (is (false? @sut/paused?)))
      (with-redefs [rl/is-key-pressed (fn [_] false)]
        (sut/handle-pause-key!)
        (is (false? @sut/paused?)))
      (finally
        (reset! sut/paused? old)))))

(deftest pause-helpers-are-repl-friendly
  (let [old @sut/paused?]
    (try
      (is (= :paused (sut/pause!)))
      (is (true? @sut/paused?))
      (is (= :running (sut/resume!)))
      (is (false? @sut/paused?))
      (is (= :paused (sut/toggle-pause!)))
      (is (= :running (sut/toggle-pause!)))
      (finally
        (reset! sut/paused? old)))))

(deftest paused-frame-freezes-update-and-shows-repl-edits
  (let [old-paused @sut/paused?
        old-state @sut/state
        updates (atom 0)
        seen (atom [])
        cfg {:background rl/RAYWHITE
             :update (fn [s _] (swap! updates inc) (update s :n inc))
             :draw (fn [s] (swap! seen conj (:n s)))
             :footer nil}]
    (try
      (reset! sut/paused? true)
      (reset! sut/state {:n 0})
      (with-redefs [rl/get-frame-time (fn [] 0.016)
                    rl/is-key-pressed (fn [_] false)
                    sut/draw-paused-banner! (fn [& _] nil)
                    rl/begin-drawing (fn [] nil)
                    rl/clear-background (fn [_] nil)
                    rl/end-drawing (fn [] nil)]
        (@(var sut/frame!) cfg)
        (is (= [0] @seen))
        (is (= 0 @updates))
        (swap! sut/state assoc :n 42)
        (@(var sut/frame!) cfg)
        (is (= [0 42] @seen))
        (is (= 0 @updates))
        (is (= {:n 42} @sut/state))
        (sut/resume!)
        (@(var sut/frame!) cfg)
        (is (= [0 42 43] @seen))
        (is (= 1 @updates))
        (is (= {:n 43} @sut/state)))
      (finally
        (reset! sut/paused? old-paused)
        (reset! sut/state old-state)))))

(deftest every-lesson-frame-handles-f
  (let [toggles (atom 0)
        old-paused @sut/paused?
        cfg {:background rl/RAYWHITE
             :update (fn [s _] s)
             :draw (fn [_] nil)
             :footer nil}]
    (try
      (reset! sut/paused? false)
      (with-redefs [rl/get-frame-time (fn [] 0.016)
                    rl/is-key-pressed (fn [key] (= rl/KEY-F key))
                    rl/toggle-fullscreen #(swap! toggles inc)
                    rl/begin-drawing (fn [] nil)
                    rl/clear-background (fn [_] nil)
                    rl/end-drawing (fn [] nil)]
        (@(var sut/frame!) cfg)
        (is (= 1 @toggles))
        (is (false? @sut/paused?)))
      (finally
        (reset! sut/paused? old-paused)))))

(deftest footer-advertises-fullscreen-key
  (let [texts (atom [])
        old-paused @sut/paused?]
    (try
      (reset! sut/paused? false)
      (with-redefs [rl/get-frame-time (fn [] 0.016)
                    rl/is-key-pressed (fn [_] false)
                    sut/draw-centered-text! (fn [text _ _ _] (swap! texts conj text))
                    sut/draw-paused-banner! (fn [& _] nil)
                    rl/begin-drawing (fn [] nil)
                    rl/clear-background (fn [_] nil)
                    rl/end-drawing (fn [] nil)]
        (@(var sut/frame!) {:background rl/RAYWHITE
                            :update (fn [s _] s)
                            :draw (fn [_] nil)
                            :footer "ESC: quit"})
        (is (= ["ESC: quit   F: fullscreen   P: pause"] @texts)))
      (finally
        (reset! sut/paused? old-paused)))))

(deftest footer-advertises-resume-while-paused
  (let [texts (atom [])
        old-paused @sut/paused?]
    (try
      (reset! sut/paused? true)
      (with-redefs [rl/get-frame-time (fn [] 0.016)
                    rl/is-key-pressed (fn [_] false)
                    sut/draw-centered-text! (fn [text _ _ _] (swap! texts conj text))
                    sut/draw-paused-banner! (fn [& _] nil)
                    rl/begin-drawing (fn [] nil)
                    rl/clear-background (fn [_] nil)
                    rl/end-drawing (fn [] nil)]
        (@(var sut/frame!) {:background rl/RAYWHITE
                            :update (fn [s _] s)
                            :draw (fn [_] nil)
                            :footer "ESC: quit"})
        (is (= ["ESC: quit   F: fullscreen   P: resume"] @texts)))
      (finally
        (reset! sut/paused? old-paused)))))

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
