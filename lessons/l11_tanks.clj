(ns l11-tanks
  "Lesson 11: Tank Battle. Grid walls, bullets, simple enemy AI and win/lose
   rules are pure functions; the runtime only supplies input and drawing.

    jolt -m l11-tanks

    (require 'l11-tanks)
    (l11-tanks/start!)     ; future returns immediately
    (l11-tanks/stop!)
    (l11-tanks/step-world l11-tanks/initial-state 0.016 {:dx 1 :dy 0})

  Homework: shorten enemy fire cooldown; walls can drop a heal pickup;
  pause and `swap!` `[:player :x]` from the REPL."
  (:require [lesson.gfx :as gfx]
            [lesson.models :as models]
            [lesson.sfx :as sfx]
            [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def cols 20)
(def rows 9)
(def cell 40)
(def oy 50)
(def world-w (* cols cell))
(def world-h (* rows cell))
(def tank-r 14.0)
(def speed 150.0)
(def bullet-speed 320.0)
(def fire-delay 0.22)

(def wall-layout
  [[6 2] [6 3] [6 4] [7 4] [13 2] [13 3] [13 4] [12 4]
   [9 6] [10 6] [9 7] [10 7] [3 1] [16 7]])

(defn make-initial []
  {:player {:x 100.0 :y 250.0 :angle 0.0 :cooldown 0.0}
   :enemies [{:x 680.0 :y 110.0 :angle 180.0 :cooldown 0.8}
             {:x 700.0 :y 330.0 :angle 180.0 :cooldown 1.4}]
   :bullets []
   :walls (set wall-layout)
   :score 0 :lives 3 :event nil :status :playing})

(def initial-state (make-initial))

(defn inside-world?
  [x y]
  (and (>= x tank-r) (<= x (- world-w tank-r))
       (>= y (+ oy tank-r)) (<= y (+ oy world-h (- tank-r)))))

(defn wall-cell
  [x y]
  [(quot (int x) cell) (quot (int (- y oy)) cell)])

(defn wall-at?
  [walls x y]
  (contains? walls (wall-cell x y)))

(defn angle-for
  [dx dy]
  (cond (pos? dx) 0.0 (neg? dx) 180.0 (pos? dy) 90.0 (neg? dy) 270.0 :else nil))

(defn move-tank
  "Pure: slide along walls, and keep the tank inside the arena."
  [walls tank dx dy dt]
  (let [step (* speed (double dt))
        nx (+ (:x tank) (* dx step))
        ny (+ (:y tank) (* dy step))
        tank (if (and (inside-world? nx (:y tank)) (not (wall-at? walls nx (:y tank))))
               (assoc tank :x nx) tank)
        tank (if (and (inside-world? (:x tank) ny) (not (wall-at? walls (:x tank) ny)))
               (assoc tank :y ny) tank)]
    (if-let [a (angle-for dx dy)] (assoc tank :angle a) tank)))

(defn fire
  [tank friendly?]
  (let [rad (/ (* (:angle tank) Math/PI) 180.0)]
    {:x (:x tank) :y (:y tank)
     :vx (* bullet-speed (Math/cos rad))
     :vy (* bullet-speed (Math/sin rad))
     :friendly? friendly?}))

(defn hit-tank?
  [bullet tank]
  (and (<= (Math/abs (- (:x bullet) (:x tank))) (+ tank-r 4.0))
       (<= (Math/abs (- (:y bullet) (:y tank))) (+ tank-r 4.0))))

(defn advance-bullets
  "Pure: move bullets, destroy walls they hit, drop ones that leave the arena."
  [walls bullets dt]
  (loop [walls walls remaining bullets kept []]
    (if (empty? remaining)
      [walls kept]
      (let [b (first remaining)
            nx (+ (:x b) (* (:vx b) (double dt)))
            ny (+ (:y b) (* (:vy b) (double dt)))
            wc (wall-cell nx ny)]
        (cond
          (not (inside-world? nx ny)) (recur walls (rest remaining) kept)
          (contains? walls wc) (recur (disj walls wc) (rest remaining) kept)
          :else (recur walls (rest remaining)
                       (conj kept (assoc b :x nx :y ny))))))))

(defn enemy-step
  "Pure: enemies chase the player on one axis and fire when their timer ends."
  [walls enemies player dt]
  (mapv (fn [e]
          (let [dx (Math/signum (double (- (:x player) (:x e))))
                dy (Math/signum (double (- (:y player) (:y e))))
                e (if (> (Math/abs (- (:x player) (:x e)))
                         (Math/abs (- (:y player) (:y e))))
                    (move-tank walls e dx 0 dt)
                    (move-tank walls e 0 dy dt))
                cooldown (- (:cooldown e) (double dt))
                just-fired? (<= cooldown 0.0)]
            (assoc e :cooldown (if just-fired? 1.2 cooldown)
                     :just-fired? just-fired?)))
        enemies))

(defn step-world
  "Pure: one frame. `controls` is {:dx .. :dy .. :fire? ..}."
  [s dt controls]
  (if (not= :playing (:status s))
    s
    (let [walls (:walls s)
          player (move-tank walls (:player s)
                            (:dx controls) (:dy controls) dt)
          player (update player :cooldown - (double dt))
          firing? (and (:fire? controls) (<= (:cooldown player) 0.0))
          player (if firing? (assoc player :cooldown fire-delay) player)
          waves (if firing? [(fire player true)] [])
          enemies (enemy-step walls (:enemies s) player dt)
          waves (into waves (for [e enemies :when (:just-fired? e)]
                              (fire e false)))
          [walls bullets] (advance-bullets walls
                                           (into (:bullets s) waves) dt)
          hit-enemy (first (for [b bullets f enemies
                                 :when (and (:friendly? b) (hit-tank? b f))]
                             [b f]))
          hit-player (first (for [b bullets
                                  :when (and (not (:friendly? b))
                                             (hit-tank? b player))]
                              b))
          bullets (vec (remove (fn [b]
                                 (or (= b (first hit-enemy))
                                     (= b hit-player))) bullets))
          enemies (if hit-enemy
                    (vec (remove #(= % (second hit-enemy)) enemies))
                    enemies)
          lives (if hit-player (dec (:lives s)) (:lives s))
          score (if hit-enemy (inc (:score s)) (:score s))
          status (cond (zero? lives) :lost (empty? enemies) :won :else :playing)
          event (cond hit-player :hurt hit-enemy :hit :else nil)]
      (assoc s :player player :enemies enemies :bullets bullets
             :walls walls :lives lives :score score :status status
             :event event))))

(defn update-state!
  [s dt]
  (if (rl/is-key-pressed rl/KEY-R)
    (make-initial)
    (let [controls {:dx (cond (or (rl/is-key-down rl/KEY-LEFT)
                                  (rl/is-key-down rl/KEY-A)) -1
                              (or (rl/is-key-down rl/KEY-RIGHT)
                                  (rl/is-key-down rl/KEY-D)) 1
                              :else 0)
                    :dy (cond (or (rl/is-key-down rl/KEY-UP)
                                  (rl/is-key-down rl/KEY-W)) -1
                              (or (rl/is-key-down rl/KEY-DOWN)
                                  (rl/is-key-down rl/KEY-S)) 1
                              :else 0)
                    :fire? (or (rl/is-key-down rl/KEY-SPACE)
                               (rl/is-mouse-button-down rl/MOUSE-LEFT))}
          next-state (step-world s (double dt) controls)]
      (case (:event next-state)
        :hit (sfx/play! :hit)
        :hurt (sfx/play! :hurt)
        nil)
      ;; Events are one-shot. A won/lost state freezes step-world, so leaving
      ;; :event here would replay the same sound on every later frame.
      (assoc next-state :event nil))))

;; Presentation knob only: (reset! l11-tanks/tank-model :tank-simple) brings
;; back the original rectangle-and-arrow tank. Game rules never read this.
(defonce tank-model (atom :tank-detail))

(defn draw-tank!
  [tank color]
  (models/draw! @tank-model
                (assoc (select-keys tank [:x :y :angle]) :color color)))

(defn draw!
  [{:keys [player enemies bullets walls score lives status]}]
  (rl/clear-background (rl/rgba 30 35 30 255))
  (rl/draw-rectangle 0 oy world-w world-h (rl/rgba 46 58 42 255))
  (gfx/draw-cells! walls cell 0 oy (rl/rgba 120 90 60 255))
  (doseq [b bullets]
    (rl/draw-circle (int (:x b)) (int (:y b)) (float 4)
                    (if (:friendly? b) rl/YELLOW rl/RED)))
  (doseq [e enemies] (draw-tank! e rl/RED))
  (draw-tank! player rl/BLUE)
  (rl/draw-text (str "score " score "    lives " lives) 20 20 20 rl/WHITE)
  (case status
    :won (gfx/draw-centered! "YOU WIN - press R" 220 30 rl/YELLOW)
    :lost (gfx/draw-centered! "GAME OVER - press R" 220 30 rl/RED)
    nil))

(runtime/deflesson :l11
  {:title "Jolt + raylib - lesson 11: tank battle"
   :width 800 :height 500
   :initial-state initial-state
   :update update-state!
   :draw draw!
   :footer "WASD / arrows: drive   space / mouse: fire   R: restart"
   :setup (fn [] (sfx/setup! {:hit [700 0.15 :up]
                              :hurt [110 0.3 :down]}))
   :teardown sfx/teardown!})

(comment
  (start!)
  (stop!)
  )
