(ns l10-flappy
  "Lesson 10: Flappy Bird. Physics, pipes and collision are pure; the window
   only draws them. Mouse or space flaps.

    jolt -m l10-flappy

    (require 'l10-flappy)
    (l10-flappy/start!)     ; future returns immediately
    (l10-flappy/stop!)
    (l10-flappy/step-world l10-flappy/initial-state 0.016 true 0.5)

  Homework: shrink the gap as score grows; `reset!` `bird-model` while
  playing; unit-test `pipe-hit?` with a tiny gap."
  (:require [lesson.gfx :as gfx]
            [lesson.models :as models]
            [lesson.sfx :as sfx]
            [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def bird-x 160.0)
(def bird-r 12.0)
(def ground-y 400)
(def pipe-w 60.0)
(def gap-h 130)
(def pipe-speed 160.0)
(def gravity 900.0)
(def flap-v -330.0)
(def spawn-interval 1.7)

(def initial-state
  {:y 200.0 :v 0.0
   :pipes [{:x 520.0 :gap 180 :passed? false}]
   :score 0 :spawn-t 0.0 :t 0.0
   :event nil :game-over? false})

(defn new-pipe
  "Pure: gap position from an explicit 0..1 fraction."
  [x gap-frac]
  {:x x
   :gap (int (+ 60.0 (* (double gap-frac) (- ground-y gap-h 140))))
   :passed? false})

(defn pipe-hit?
  "Pure: circle-vs-two-rectangles, simplified with an AABB test."
  [y pipe]
  (let [left (- bird-x bird-r)
        right (+ bird-x bird-r)
        px (:x pipe)]
    (and (< left (+ px pipe-w)) (> right px)
         (or (< (- y bird-r) (:gap pipe))
             (> (+ y bird-r) (+ (:gap pipe) gap-h))))))

(defn step-world
  "Pure: one physics frame. `gap-frac` is only used when a new pipe spawns."
  [s dt flap? gap-frac]
  (if (:game-over? s)
    s
    (let [v (if flap? flap-v (+ (:v s) (* gravity (double dt))))
          y (+ (:y s) (* v (double dt)))
          crashed? (or (< y bird-r)
                       (> (+ y bird-r) ground-y)
                       (some #(pipe-hit? y %) (:pipes s)))
          pipes (vec (for [p (:pipes s)]
                       (assoc p :x (- (:x p) (* pipe-speed (double dt))))))
          pipes (vec (remove #(< (:x %) (- pipe-w)) pipes))
          passed (filter #(and (not (:passed? %)) (< (+ (:x %) pipe-w) bird-x))
                         pipes)
          pipes (mapv (fn [p]
                        (if (some #{p} passed) (assoc p :passed? true) p))
                      pipes)
          spawn-t (+ (:spawn-t s) (double dt))
          pipes (if (>= spawn-t spawn-interval)
                  (conj pipes (new-pipe 820.0 gap-frac))
                  pipes)
          score (+ (:score s) (count passed))]
      (assoc s :y y :v v :pipes pipes
             :spawn-t (if (>= spawn-t spawn-interval) 0.0 spawn-t)
             :score score
             :t (+ (:t s) (double dt))
             :event (cond crashed? :crash
                          (pos? (count passed)) :score
                          flap? :flap
                          :else nil)
             :game-over? crashed?))))

(defn update-state!
  [s dt]
  (if (rl/is-key-pressed rl/KEY-R)
    initial-state
    (let [flap? (or (rl/is-key-pressed rl/KEY-SPACE)
                    (rl/is-key-pressed rl/KEY-UP)
                    (rl/is-key-pressed rl/KEY-W)
                    (rl/is-mouse-button-pressed rl/MOUSE-LEFT))
          next-state (step-world s (double dt) flap? (rand))]
      (case (:event next-state)
        :flap (sfx/play! :flap)
        :score (sfx/play! :score)
        :crash (sfx/play! :crash)
        nil)
      ;; Play once, then clear: a crashed bird freezes step-world, so a stale
      ;; :event would otherwise beep on every subsequent frame.
      (assoc next-state :event nil))))

(defn draw-pipe!
  [pipe]
  (let [x (int (:x pipe))]
    (rl/draw-rectangle x 0 (int pipe-w) (:gap pipe) rl/GREEN)
    (rl/draw-rectangle x (+ (:gap pipe) gap-h) (int pipe-w)
                       (- ground-y (:gap pipe) gap-h) rl/GREEN)
    (rl/draw-rectangle-lines x 0 (int pipe-w) (:gap pipe) rl/DARKGRAY)
    (rl/draw-rectangle-lines x (+ (:gap pipe) gap-h) (int pipe-w)
                             (- ground-y (:gap pipe) gap-h) rl/DARKGRAY)))

;; A presentation knob, not game state: swap the bird without touching physics.
;; (reset! l10-flappy/bird-model :bird-ball) restores the original polygon.
(defonce bird-model (atom :bird-gull))

(defn draw-bird!
  [y t v]
  ;; No :color here: the ball keeps its yellow default, the gull uses its own
  ;; grey/white palette. `:v` pitches the bird; `:phase` flaps the wing.
  (models/draw! @bird-model
                {:x bird-x :y y :phase t :radius bird-r :v v}))

(defn draw!
  [{:keys [y v pipes score game-over? t]}]
  (rl/clear-background rl/SKYBLUE)
  (doseq [p pipes] (draw-pipe! p))
  (rl/draw-rectangle 0 ground-y 800 (- 450 ground-y) (rl/rgba 145 120 70 255))
  (draw-bird! y t v)
  (rl/draw-text (str "score " score) 20 20 28 rl/DARKGRAY)
  (when game-over?
    (gfx/draw-centered! "GAME OVER - press R" 200 30 rl/RED)))

(runtime/deflesson :l10
  {:title "Jolt + raylib - lesson 10: flappy bird"
   :initial-state initial-state
   :update update-state!
   :draw draw!
   :footer "space / up / W / mouse: flap   R: restart"
   :setup (fn [] (sfx/setup! {:flap [520 0.07 :up]
                              :score [880 0.12 :flat]
                              :crash [150 0.3 :down]}))
   :teardown sfx/teardown!})

(comment
  (start!)
  (stop!)
  (reset! bird-model :bird-ball)
  )
