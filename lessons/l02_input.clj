(ns l02-input
  "Lesson 2: held keys, edge-triggered keys, and dt-based movement.

    jolt -m l02-input

    (require 'l02-input)
    (l02-input/start!)     ; future returns immediately
    (l02-input/stop!)

  LEFT/RIGHT hold to move, R resets once. All loop plumbing is in
  `lesson.runtime`; this file only supplies state, update and draw.

  Homework: add UP/DOWN; try acceleration instead of constant 320.0;
  pause with P and `swap!` `:x` from the REPL."
  (:require [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def initial-state {:x 370.0 :y 195.0 :resets 0})

(defn update-state!
  "One step: read held keys (state), move by dt, clamp to the window.
   R is an edge-triggered reset: one action per physical press."
  [s dt]
  (if (rl/is-key-pressed rl/KEY-R)
    (assoc initial-state :resets (inc (:resets s)))
    (let [dir (cond (rl/is-key-down rl/KEY-LEFT) -1
                    (rl/is-key-down rl/KEY-RIGHT) 1
                    :else 0)
          next-x (+ (:x s) (* 320.0 dir dt))]
      (assoc s :x (max 20.0 (min 720.0 next-x))))))

(defn draw!
  [{:keys [x y resets]}]
  (rl/draw-rectangle (int x) (int y) 60 60 rl/BLUE)
  (rl/draw-text (str "resets: " resets) 20 20 20 rl/DARKGRAY))

(runtime/deflesson :l02
  {:title "Jolt + raylib - lesson 2"
   :initial-state initial-state
   :update #'update-state!
   :draw #'draw!
   :footer "LEFT/RIGHT: hold to move   R: reset once"})

(comment
  (start!)
  (stop!)

  ;; Pause with P, edit state in the REPL, then resume:
  (lesson.runtime/pause!)
  (swap! lesson.runtime/state assoc :x 100.0 :resets 42)
  (lesson.runtime/resume!)

  ;; 作业
  (defn update-state!
    "One step: read held keys (state), move by dt, clamp to the window.
   R is an edge-triggered reset: one action per physical press."
    [s dt]
    (if (rl/is-key-pressed rl/KEY-R)
      (assoc initial-state :resets (inc (:resets s)))
      (let [dir-x (cond (rl/is-key-down rl/KEY-LEFT) -1
                        (rl/is-key-down rl/KEY-RIGHT) 1
                        :else 0)
            dir-y (cond (rl/is-key-down rl/KEY-UP) -1
                        (rl/is-key-down rl/KEY-DOWN) 1
                        :else 0)
            next-x (+ (:x s) (* 320.0 dir-x dt))
            next-y (+ (:y s) (* 320.0 dir-y dt))]
        (assoc s
               :x (max 20.0 (min 720.0 next-x))
               :y (max 20.0 (min 370.0 next-y))))))
  )
