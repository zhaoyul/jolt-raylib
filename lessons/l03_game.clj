(ns l03-game
  "Lesson 3: collision, score, and text layout.

    jolt -m l03-game

    (require 'l03-game)
    (l03-game/start!)     ; future returns immediately
    (l03-game/stop!)

  Catch the ball with the blue paddle. All loop plumbing is in
  `lesson.runtime`; this file only supplies state, update and draw."
  (:require [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def window-width 800)
(def window-height 450)

(def paddle-w 80)
(def paddle-h 14)
(def paddle-y 360)

(def ball-r 10.0)

(def initial-state
  {:player-x 360.0
   :ball-x   400.0
   :ball-y   35.0
   :vx       150.0
   :vy       130.0
   :score    0
   :misses   0})

(defn colliding?
  "Pure AABB test: ball bounding box vs paddle rectangle.
   No FFI here, so this is easy to call from the REPL."
  [ball-x ball-y player-x]
  (and (> (+ ball-x ball-r) player-x)
       (< (- ball-x ball-r) (+ player-x paddle-w))
       (> (+ ball-y ball-r) paddle-y)
       (< (- ball-y ball-r) (+ paddle-y paddle-h))))

(defn fresh-ball
  "Restart the ball at the top, optionally with a new horizontal direction."
  [s]
  (assoc s :ball-x (/ window-width 2.0)
         :ball-y (+ ball-r 20.0)
         :vx (if (neg? (:vx s)) -150.0 150.0)))

(defn update-state!
  "One step: R resets the round; otherwise move the player and ball by dt,
   then resolve walls / catch / miss."
  [s dt]
  (if (rl/is-key-pressed rl/KEY-R)
    initial-state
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
            (update :misses inc))

        :else
        (assoc s :player-x px :ball-x bx :ball-y by :vx vx)))))

(defn draw!
  [{:keys [player-x ball-x ball-y score misses]}]
  (rl/draw-rectangle (int player-x) paddle-y paddle-w paddle-h rl/BLUE)
  (rl/draw-circle (int ball-x) (int ball-y) (float ball-r) rl/RED)
  (runtime/draw-centered-text! "L03 - Catch the Ball" 26 24 rl/DARKGRAY)
  (rl/draw-text (str "score: " score "    misses: " misses)
                20 20 20 rl/DARKGRAY))

(runtime/deflesson :l03
  {:title "Jolt + raylib - lesson 3"
   :initial-state initial-state
   :update update-state!
   :draw draw!
   :footer "LEFT/RIGHT: move    R: reset"})
