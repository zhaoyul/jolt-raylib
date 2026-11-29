(ns l08-snake
  "Lesson 8: Snake. A deterministic, pure grid simulation driven from the REPL.

    jolt -m l08-snake

    (require 'l08-snake)
    (l08-snake/start!)     ; future returns immediately
    (l08-snake/stop!)
    (l08-snake/step-world (assoc l08-snake/initial-state :next-dir [0 1]) [])

  Arrow keys / WASD steer, R restarts. `step-world` takes an explicit sequence
  of random doubles, so every rule can be tested without a window.

  Homework: wrap at the edges instead of dying; shrink `interval` with
  score; write a test that eating twice grows the snake to length 5."
  (:require [lesson.gfx :as gfx]
            [lesson.sfx :as sfx]
            [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def cols 20)
(def rows 15)
(def cell 24)
(def ox 40)
(def oy 50)
(def interval 0.11)

(def initial-state
  {:snake [[5 7] [4 7] [3 7]]
   :dir [1 0]
   :next-dir [1 0]
   :food [12 7]
   :score 0
   :acc 0.0
   :event nil
   :game-over? false})

(defn inside?
  [[x y]]
  (and (<= 0 x (dec cols)) (<= 0 y (dec rows))))

(defn opposite?
  [a b]
  (= a [(- (first b)) (second b)]))

(defn turn
  "Pure: queue a direction change unless it reverses the snake."
  [s dir]
  (if (opposite? dir (:dir s)) s (assoc s :next-dir dir)))

(defn place-food
  "Pure: choose a free cell from an explicit rng sequence of doubles."
  [snake rng]
  (let [c (long (* (double (first rng)) cols))
        r (long (* (double (second rng)) rows))
        spot [c r]]
    (if (some #{spot} snake)
      (place-food snake (drop 2 rng))
      spot)))

(defn step-world
  "Pure: advance one grid tick. `rng` supplies doubles only when food is eaten."
  [s rng]
  (if (:game-over? s)
    s
    (let [dir (:next-dir s)
          [hx hy] (first (:snake s))
          head [(+ hx (first dir)) (+ hy (second dir))]
          eating? (= head (:food s))
          body (if eating? (:snake s) (butlast (:snake s)))
          s (assoc s :dir dir :event nil)]
      (if (or (not (inside? head)) (some #{head} body))
        (assoc s :game-over? true :event :crash)
        (let [snake (vec (cons head body))]
          (if eating?
            (assoc s :snake snake
                   :score (inc (:score s))
                   :food (place-food snake rng)
                   :event :eat)
            (assoc s :snake snake)))))))

(defn fresh-game
  [rng]
  (assoc initial-state :food (place-food (:snake initial-state) rng)))

(defn update-state!
  [s dt]
  (let [dir (cond
              (or (rl/is-key-down rl/KEY-LEFT) (rl/is-key-down rl/KEY-A)) [-1 0]
              (or (rl/is-key-down rl/KEY-RIGHT) (rl/is-key-down rl/KEY-D)) [1 0]
              (or (rl/is-key-down rl/KEY-UP) (rl/is-key-down rl/KEY-W)) [0 -1]
              (or (rl/is-key-down rl/KEY-DOWN) (rl/is-key-down rl/KEY-S)) [0 1]
              :else nil)
        s (if (rl/is-key-pressed rl/KEY-R)
            (fresh-game (repeatedly rand))
            (if dir (turn s dir) s))
        acc (+ (:acc s) (double dt))]
    (if (or (:game-over? s) (< acc interval))
      (assoc s :acc acc :event nil)
      (let [next-state (step-world (assoc s :acc (- acc interval))
                                   (repeatedly rand))]
        (case (:event next-state)
          :eat (sfx/play! :eat)
          :crash (sfx/play! :crash)
          nil)
        (assoc next-state :event nil)))))

(defn draw!
  [{:keys [snake food score game-over?]}]
  (gfx/draw-board! cols rows cell ox oy
                   (rl/rgba 32 48 40 255) (rl/rgba 40 60 48 255))
  (let [[fx fy] food]
    (rl/draw-circle (+ ox (* fx cell) (/ cell 2))
                    (+ oy (* fy cell) (/ cell 2))
                    (float 8) rl/RED))
  (gfx/draw-cells! snake cell ox oy rl/GREEN)
  (when-let [[hx hy] (first snake)]
    (gfx/draw-rounded-cell! hx hy cell ox oy 0.4 rl/YELLOW))
  (rl/draw-text (str "score " score) 20 20 20 rl/DARKGRAY)
  (when game-over?
    (gfx/draw-centered! "GAME OVER - press R"
                        (int (+ oy (/ (* rows cell) 2.0))) 28 rl/RED)))

(runtime/deflesson :l08
  {:title "Jolt + raylib - lesson 8: snake"
   :initial-state initial-state
   :update update-state!
   :draw draw!
   :footer "arrows / WASD: steer   R: restart"
   :setup (fn [] (sfx/setup! {:eat [880 0.08 :up]
                              :crash [140 0.25 :down]}))
   :teardown sfx/teardown!})

(comment
  (start!)
  (stop!)
  )
