(ns l12-models
  "Lesson 12: the model gallery. A small, executable index of every visual
   model, so you can inspect one component without starting a whole game.

     jolt -m l12-models

     (require 'l12-models)
     (l12-models/start!)
     (l12-models/stop!)

   Keys 1/2 pick the bird model, 3/4 the tank model. The right-hand previews
   show the current pick. L10 and L11 expose the same choice as plain atoms:

     (reset! l10-flappy/bird-model :bird-ball)
     (reset! l11-tanks/tank-model :tank-simple)

   Appendix to L10/L11, not a 3D lesson (that is L18).

   Homework: add `:bird-kite` or `:tank-box` in `lesson.models` and
   select it here; drive gull wings from a key instead of four phases."
  (:require [lesson.models :as models]
            [lesson.runtime :as runtime]
            [raylib.ffi :as rl]))

(def bird-choices [:bird-ball :bird-gull])
(def tank-choices [:tank-simple :tank-detail])

;; A dark case makes the white gull and the blue tank readable at a glance.
(def background (rl/rgba 24 30 42 255))
(def ink (rl/rgba 226 235 244 255))
(def muted (rl/rgba 150 168 188 255))
(def rule (rl/rgba 70 84 102 255))

(def initial-state {:bird-choice 1 :tank-choice 4})

(defn selected-bird
  "Pure: keyword for the bird currently previewed on the right."
  [s]
  (nth bird-choices (dec (:bird-choice s))))

(defn selected-tank
  "Pure: keyword for the tank currently previewed on the right.
   The 3/4 keys are numbered after the birds, so 3 -> index 0, 4 -> index 1."
  [s]
  (nth tank-choices (- (:tank-choice s) 3)))

(defn update-state!
  [s _]
  (cond
    (rl/is-key-pressed rl/KEY-ONE)   (assoc s :bird-choice 1)
    (rl/is-key-pressed rl/KEY-TWO)   (assoc s :bird-choice 2)
    (rl/is-key-pressed rl/KEY-THREE) (assoc s :tank-choice 3)
    (rl/is-key-pressed rl/KEY-FOUR)  (assoc s :tank-choice 4)
    :else s))

(defn- label!
  [text x y]
  (rl/draw-text text (int x) (int y) 12 muted))

(defn- bird-ctx
  "Only the old polygon needs an explicit colour; the gull has its own palette."
  [model opts]
  (if (= model :bird-ball) (assoc opts :color rl/YELLOW) opts))

(defn draw-bird-row!
  [s]
  (rl/draw-text "BIRDS - 1: ball (old)   2: gull (new)" 20 8 18 ink)
  ;; Four phases show one full wing beat without animating anything.
  (let [phases [0.0 0.114 0.227 0.341]]
    (dotimes [i 4]
      (let [x (+ 100.0 (* 130.0 i))
            phase (nth phases i)]
        (models/draw! :bird-gull {:x x :y 70.0 :phase phase})
        (label! (str "phase " phase) (- x 40.0) 106))))
  (let [choice (selected-bird s)]
    (label! "selected:" 632 30)
    (models/draw! choice
                  (bird-ctx choice {:x 690.0 :y 70.0 :phase 0.114
                                    :scale 1.6 :radius 12.0}))
    (label! (name choice) 632 106)))

(defn draw-tank-row!
  [s]
  (rl/draw-line 0 145 800 145 rule)
  (rl/draw-text "TANKS - 3: simple (old)   4: detail (new)" 20 155 18 ink)
  (let [angles [0.0 45.0 90.0 180.0]]
    (dotimes [i 4]
      (let [x (+ 100.0 (* 130.0 i))
            angle (nth angles i)]
        (models/draw! :tank-detail {:x x :y 270.0 :angle angle :color rl/BLUE})
        (label! (str "angle " angle) (- x 35.0) 320))))
  (let [choice (selected-tank s)]
    (label! "selected:" 632 230)
    (models/draw! choice {:x 690.0 :y 270.0 :angle 45.0 :scale 1.5
                          :color rl/BLUE})
    (label! (name choice) 632 320)))

(defn draw!
  [s]
  (rl/clear-background background)
  (draw-bird-row! s)
  (rl/draw-line 0 350 800 350 rule)
  (draw-tank-row! s)
  (rl/draw-text "A model is one function of {:x :y :angle/:phase :scale :color}."
                20 370 14 ink)
  (rl/draw-text "Swap live with (reset! l10-flappy/bird-model ...) / l11-tanks/tank-model."
                20 392 12 muted))

(runtime/deflesson :l12
  {:title "Jolt + raylib - lesson 12: model gallery"
   :background background
    :initial-state initial-state
   :update update-state!
   :draw draw!
   :footer "1/2: bird model   3/4: tank model"})

(comment
  (start!)
  (stop!)
  )
