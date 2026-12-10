(ns l04-camera
  "Lesson 4: Camera2D and a scrolling world.

    jolt -m l04-camera

    (require 'l04-camera)
    (l04-camera/start!)     ; future returns immediately
    (l04-camera/stop!)

  WASD / arrow keys move the player around a 2400x1600 world while the camera
  follows. Q / E zoom out / in, R resets. Loop plumbing lives in
  `lesson.runtime`; this file only supplies state, update and draw.
  Camera2D layout lives in `raylib.ffi`, this file only fills fields.

  Homework: add `:rotation` and two keys to spin the camera; draw a
  world-space door that sets an `inside` HUD; probe `clamp` in the REPL."
  (:require [jolt.ffi :as ffi]
            [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def world-width 2400)
(def world-height 1600)
(def player-size 40)
(def move-speed 260.0)
(def min-zoom 0.1)
(def max-zoom 5.0)

(def initial-state
  {:player-x 400.0
   :player-y 300.0
   :zoom      1.0
   :rotation 0.0})

(defn clamp
  "Keep `v` inside [lo, hi]. Pure, so it is easy to call from the REPL."
  [v lo hi]
  (max lo (min hi v)))

(defn update-state!
  "One step: move the player in world coordinates by dt, adjust zoom, reset on R."
  [s dt]
  (if (rl/is-key-pressed rl/KEY-R)
    initial-state
    (let [dx (cond (or (rl/is-key-down rl/KEY-LEFT) (rl/is-key-down rl/KEY-A)) -1
                   (or (rl/is-key-down rl/KEY-RIGHT) (rl/is-key-down rl/KEY-D)) 1
                   :else 0)
          dy (cond (or (rl/is-key-down rl/KEY-UP) (rl/is-key-down rl/KEY-W)) -1
                   (or (rl/is-key-down rl/KEY-DOWN) (rl/is-key-down rl/KEY-S)) 1
                   :else 0)
          dr (cond (rl/is-key-down rl/KEY-K) (- (* 15 dt))
                   (rl/is-key-down rl/KEY-L) (+ (* 15 dt))
                   :else 0)
          step (* move-speed dt)
          zoom (cond-> (:zoom s)
                 (rl/is-key-down rl/KEY-Q) (- (* 1.5 dt))
                 (rl/is-key-down rl/KEY-E) (+ (* 1.5 dt)))
          rotation (+ (:rotation s) dr)]
      (assoc s
             :player-x (clamp (+ (:player-x s) (* step dx))
                              0.0 (- world-width player-size))
             :player-y (clamp (+ (:player-y s) (* step dy))
                              0.0 (- world-height player-size))
             :zoom (clamp zoom min-zoom max-zoom)
             :rotation (float rotation)))))

(defn write-camera!
  "Fill Camera2D storage at `p` from lesson state. Nested Vector2 fields are
   written with a path, and every C float gets a real Jolt Float."
  [p {:keys [player-x player-y zoom rotation]}]
  (ffi/write p rl/camera2d-layout
             {:offset {:x (/ (rl/get-screen-width) 2.0)
                       :y (/ (rl/get-screen-height) 2.0)}
              :target {:x (+ player-x 20.0)
                       :y (+ player-y 20.0)}
              :rotation rotation
              :zoom zoom}))

(defn draw-world!
  "Everything here is in world coordinates; Camera2D transforms it for us."
  [{:keys [player-x player-y]}]
  ;; 48 cells of 50 pixels cover the 2400-wide world.
  (rl/draw-grid 48 (float 50.0))
  (rl/draw-rectangle 200 200 180 120 rl/SKYBLUE)
  (rl/draw-rectangle 1500 900 240 160 rl/ORANGE)
  (rl/draw-rectangle 2100 250 120 320 rl/MAGENTA)
  (rl/draw-rectangle (int player-x) (int player-y) player-size player-size rl/BLUE))

(defn draw-hud!
  "Screen-space text, drawn after EndMode2D so zoom does not scale it."
  [{:keys [player-x player-y zoom rotation]}]
  (rl/draw-text (str "world: " (int player-x) ", " (int player-y))
                20 20 20 rl/DARKGRAY)
  (rl/draw-text (str "zoom: " zoom) 20 48 20 rl/DARKGRAY)
  (rl/draw-text (str "rotate: " rotation) 20 68 20 rl/DARKGRAY))

(defn draw!
  [s]
  ;; One 24-byte Camera2D, passed to C by value. EndMode2D runs in `finally`
  ;; so a drawing error cannot leave raylib stuck in 2D camera mode.
  (ffi/with-layout [cam rl/camera2d-layout]
    (write-camera! cam s)
    (rl/begin-mode-2d cam)
    (try
      (draw-world! s)
      (finally (rl/end-mode-2d))))
  (draw-hud! s))

(runtime/deflesson :l04
  {:title "Jolt + raylib - lesson 4"
   :initial-state #'initial-state
   :update #'update-state!
   :draw #'draw!
   :footer "WASD / arrows: move   Q/E: zoom  K/L: Rotate  R: reset"})

(comment
  (start!)
  (stop!)
  (runtime/status)
  )
