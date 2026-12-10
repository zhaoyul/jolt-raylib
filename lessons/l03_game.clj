(ns l03-game
  "Lesson 3: collision, score, and text layout.

    jolt -m l03-game

    (require 'l03-game)
    (l03-game/start!)     ; future returns immediately
    (l03-game/stop!)

  Catch the ball with the blue paddle. Centering uses `rl/measure-text`
  directly in `draw!`. All loop plumbing is in `lesson.runtime`.

  Homework: GAME OVER after 3 misses; change ball colour on wall bounce;
  add two more `colliding?` cases in the comment block."
  (:require [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def window-width 800)
(def window-height 450)

(def paddle-w 80)
(def paddle-h 14)
(def paddle-y 360)

(def ball-r 10.0)

(def initial-state
  {:player-x  360.0
   :ball-x    400.0
   :ball-y    35.0
   :vx        150.0
   :vy        130.0
   :score     0
   :misses    0
   :game-over false})

(defn colliding?
  "Pure AABB test: ball bounding box vs paddle rectangle.
   No FFI here, so this is easy to call from the REPL."
  [ball-x ball-y player-x]
  (and (> (+ ball-x ball-r) player-x)
       (< (- ball-x ball-r) (+ player-x paddle-w))
       (> (+ ball-y ball-r) paddle-y)
       (< (- ball-y ball-r) (+ paddle-y paddle-h))))

(defn random-ball
  "Fresh ball values: random start x, direction and speed. Impure on purpose;
   everything else in this lesson stays pure and REPL-testable."
  []
  {:ball-x (+ 60.0 (rand (- window-width 120.0)))
   :ball-y (+ ball-r 20.0)
   :vx (* (if (< (rand) 0.5) -1.0 1.0)
          (+ 110.0 (rand 90.0)))
   :vy (+ 110.0 (rand 70.0))})

(defn fresh-ball
  "Restart the ball at the top with a randomized position and velocity."
  [s]
  (merge s (random-ball)))

(defn- update-game-over [s]
  (assoc s :game-over (>= (:misses s) 3)))

(defn update-state!
  "One step: R resets the round; otherwise move the player and ball by dt,
   then resolve walls / catch / miss."
  [s dt]
  (let [dir (cond (rl/is-key-down rl/KEY-LEFT) -1
                  (rl/is-key-down rl/KEY-RIGHT) 1
                  :else 0)
        px (max 0.0
                (min (- window-width paddle-w)
                     (+ (:player-x s) (* 320.0 dir dt))))
        bx (+ (:ball-x s) (* (:vx s) dt))
        by (+ (:ball-y s) (* (:vy s) dt))
        [bx vx] (cond
                  (< bx ball-r)
                  [ball-r (abs (:vx s))]

                  (> bx (- window-width ball-r))
                  [(- window-width ball-r) (- (abs (:vx s)))]

                  :else
                  [bx (:vx s)])]
    (cond
      (rl/is-key-pressed rl/KEY-R)
      (merge initial-state (random-ball))

      ;; Caught: score, then send it back to the top.
      (colliding? bx by px)
      (-> s
          (assoc :player-x px)
          (fresh-ball)
          (update :score inc))

      ;; Fell past the bottom: count a miss and restart.
      (> by (+ window-height ball-r))
      (-> s
          (assoc :player-x px)
          (fresh-ball)
          (update :misses inc)
          (update-game-over))

      (:game-over s)
      s

      :else
      (assoc s :player-x px :ball-x bx :ball-y by :vx vx))))

(defn draw-game-over-banner!
  "Dim the virtual canvas and show why the world is frozen. Drawn after the
   lesson so REPL edits are still visible behind the tint."
  [width height]
  (let [text "GAMEOVER - edit rt/state in nREPL, R to Restart"
        size 18
        w (rl/measure-text text size)
        x (int (/ (- (double width) (double w)) 2.0))
        y (int (- (/ (double height) 2.0) 16.0))]
    (rl/draw-rectangle 0 0 (int width) (int height) (rl/rgba 8 12 18 110))
    (rl/draw-rectangle (- x 12) (- y 10) (+ w 24) 38 (rl/rgba 8 12 18 210))
    (rl/draw-text text x y size rl/WHITE)))

(defn draw-gameover-banner! [s]
  (when (:game-over s)
    (draw-game-over-banner! window-width window-height))
  (runtime/draw-error-banner! window-width window-height))

(defn draw!
  [{:keys [player-x ball-x ball-y score misses] :as s}]
  (rl/draw-rectangle (int player-x) paddle-y paddle-w paddle-h rl/BLUE)
  (rl/draw-circle (int ball-x) (int ball-y) (float ball-r) rl/RED)
  (let [title "L03 - Catch the Ball"
        size 24
        x (int (/ (- window-width (rl/measure-text title size)) 2))]
    (rl/draw-text title x 26 size rl/DARKGRAY))
  (rl/draw-text (str "score: " score "    misses: " misses)
                20 20 20 rl/DARKGRAY)
  (draw-gameover-banner! s))

(runtime/deflesson :l03
  {:title "Jolt + raylib - lesson 3"
   :initial-state (merge initial-state (random-ball))
   :update #'update-state!
   :draw draw!
   :footer "LEFT/RIGHT: move    R: reset"})

(comment
  (lesson.runtime/start! :l03)
  (lesson.runtime/stop!)
  (lesson.runtime/status)
  )
