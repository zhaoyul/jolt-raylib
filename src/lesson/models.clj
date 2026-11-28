(ns lesson.models
  "Swappable visual models for the game lessons.

   A model is just a function of one plain map, e.g.

     {:x 160.0 :y 200.0 :angle 0.0 :phase 0.42 :scale 1.0 :color rl/YELLOW}

   Drawing stays out of the lessons: L10 and L11 pick a model from `models`,
   the gallery in L12 shows every model on its own. Animation comes from
   `:phase` (elapsed seconds) supplied by the game; a model stores no state, so
   `step-world` stays pure and the same model can be reused anywhere.

   Models describe their parts in local coordinates (forward = +x) and use
   `lesson.gfx/rotate-point` to place them. That keeps the shapes readable as
   data instead of a pile of screen-space numbers.

   These functions are only safe inside Begin/EndDrawing, because they call
   raylib. The small helpers (`gull-wing-angle`, `models`) are pure and tested."
  (:require [jolt.ffi :as ffi]
            [lesson.gfx :as gfx]
            [raylib.ffi :as rl]))

(def two-pi 6.283185307179586)

(defn gull-wing-angle
  "Pure: wing lift in degrees at `phase` seconds, 2.2 beats per second.
   Positive means wings up (the drawing code negates it for screen y).
   No hidden state."
  [phase]
  (* 38.0 (Math/sin (* two-pi 2.2 (double phase)))))

;; A small palette: a grey-backed gull with a white belly, dark wing tips and
;; an orange bill. Named constants make the drawing code read like a recipe.
(def gull-body (rl/rgba 226 233 240 255))
(def gull-belly (rl/rgba 250 251 252 255))
(def gull-outline (rl/rgba 118 132 148 255))
(def gull-wing (rl/rgba 241 245 249 255))
(def gull-wing-far (rl/rgba 176 188 200 255))
(def gull-wing-tip (rl/rgba 66 78 92 255))
(def gull-beak (rl/rgba 255 166 44 255))
(def gull-beak-tip (rl/rgba 188 94 24 255))

;; ---------------------------------------------------------------------------
;; Birds
;; ---------------------------------------------------------------------------

(defn draw-ball-bird!
  "The original L10 bird: a seven-sided polygon. Kept so students can compare
   'good enough placeholder' with the gull below."
  [{:keys [x y color radius]}]
  (ffi/with-layout [p rl/vector2-layout]
    (ffi/write-field p rl/vector2-layout :x (float x))
    (ffi/write-field p rl/vector2-layout :y (float y))
    (rl/draw-poly p 7 (float (or radius 12.0)) (float 15) (or color rl/YELLOW))))

(defn- draw-wing!
  "One tapered wing: main triangle, dark outer third and a feather line."
  [s shoulder [ax ay] [bx by] angle color tip-color]
  (let [[sx sy] shoulder
        tip (gfx/point-on-ray sx sy angle (* 20.0 s))
        inner (gfx/point-on-ray sx sy angle (* 13.0 s))
        [ox oy] (gfx/rotate-point (first inner) (second inner)
                                  angle [0.0 (* 2.5 s)])
        feather (gfx/point-on-ray sx sy (- angle 7.0) (* 17.0 s))]
    (gfx/draw-triangle! [ax ay] [bx by] tip color)
    (gfx/draw-triangle! inner tip [ox oy] tip-color)
    (gfx/draw-segment! inner feather 0.8 tip-color)))

(defn draw-gull!
  "A grey-backed gull: layered body, wedge tail, tapered flapping wings,
   orange bill and a small eye. Default colours work on both the sky-blue
   game and the dark gallery. `:phase` drives the wings; `:scale` is only for
   the gallery's big preview."
  [{:keys [x y phase color scale]
    :or {phase 0.0 scale 1.0 color gull-body}}]
  (let [s (double scale)
        ;; Both wings beat together; screen y grows downward, hence the minus.
        sweep (- (gull-wing-angle phase))
        pt (fn [[lx ly]] [(+ x (* lx s)) (+ y (* ly s))])
        shoulder-up (pt [-2.0 -3.0])
        shoulder-down (pt [-2.0 3.0])]
    ;; far wing first, then tail / body / head, then the near wing on top
    (draw-wing! s shoulder-up (pt [-5.0 -5.0]) (pt [4.0 -2.0])
                sweep gull-wing-far gull-wing-tip)
    (gfx/draw-triangle! (pt [-13.0 0.0]) (pt [-24.0 -5.0])
                        (pt [-22.0 4.0]) color)
    (rl/draw-ellipse (float x) (float (+ y (* 2.0 s)))
                     (float (* 12.0 s)) (float (* 4.0 s)) gull-belly)
    (rl/draw-ellipse (float x) (float y)
                     (float (* 15.0 s)) (float (* 7.5 s)) color)
    (rl/draw-ellipse-lines (float x) (float y)
                           (float (* 15.0 s)) (float (* 7.5 s)) gull-outline)
    (let [[hx hy] (pt [13.0 -6.0])]
      (rl/draw-circle (int hx) (int hy) (float (* 5.0 s)) color)
      (gfx/draw-triangle! (pt [17.0 -6.0]) (pt [26.0 -3.0])
                          (pt [17.0 -1.0]) gull-beak)
      (gfx/draw-triangle! (pt [23.0 -4.0]) (pt [26.0 -3.0])
                          (pt [23.0 -2.0]) gull-beak-tip)
      (let [[ex ey] (pt [15.0 -8.0])]
        (rl/draw-circle (int ex) (int ey) (float (* 1.5 s)) rl/BLACK)
        (rl/draw-circle (int (+ ex (* 0.5 s))) (int (- ey (* 0.5 s)))
                        (float (* 0.5 s)) rl/WHITE)))
    (draw-wing! s shoulder-down (pt [-5.0 5.0]) (pt [4.0 2.0])
                sweep gull-wing gull-wing-tip)))

;; ---------------------------------------------------------------------------
;; Tanks
;; ---------------------------------------------------------------------------

(defn draw-simple-tank!
  "The original L11 tank: rectangle, circle, arrow. Kept for comparison."
  [{:keys [x y angle color]}]
  (rl/draw-rectangle (int (- x 16)) (int (- y 12)) 32 24 color)
  (rl/draw-circle (int x) (int y) (float 8) rl/DARKGRAY)
  (gfx/draw-arrow! x y angle 30.0 rl/BLACK))

(defn draw-detailed-tank!
  "Top-down tank built from local parts: road wheels inside rounded tracks,
   a sloped hull, a turret ring and hatch, a barrel with a muzzle brake and
   an antenna. `p` rotates a local point, so `:angle` still means 'degrees,
   0 = right' exactly as in the pure game logic."
  [{:keys [x y angle color scale]
    :or {angle 0.0 scale 1.0 color rl/BLUE}}]
  (let [s (double scale)
        a (double angle)
        p (fn [[lx ly]] (gfx/rotate-point x y a [(* lx s) (* ly s)]))
        shadow (rl/rgba 0 0 0 60)
        track (rl/rgba 58 64 62 255)
        wheel (rl/rgba 128 136 132 255)
        dark (rl/rgba 22 26 24 255)
        highlight (rl/rgba 255 255 255 80)]
    ;; soft drop shadow
    (gfx/draw-rounded-box! {:x (+ x (* 3.0 s)) :y (+ y (* 3.0 s))
                            :w (* 34.0 s) :h (* 30.0 s)
                            :angle a :radius (* 6.0 s) :color shadow})
    ;; two tracks, each with five road wheels
    (doseq [side [-1.0 1.0]]
      (let [[tx ty] (p [0.0 (* 13.0 side)])]
        (gfx/draw-rounded-box! {:x tx :y ty :w (* 34.0 s) :h (* 9.0 s)
                                :angle a :radius (* 4.0 s) :color track})
        (doseq [i (range 5)]
          (let [[wx wy] (p [(* (+ -12.0 (* 6.0 i)) s) (* 13.0 side)])]
            (rl/draw-circle (int wx) (int wy) (float (* 2.2 s)) wheel)))))
    ;; hull and a lighter sloped front plate
    (gfx/draw-rounded-box! {:x x :y y :w (* 30.0 s) :h (* 19.0 s)
                            :angle a :radius (* 5.0 s) :color color})
    (gfx/draw-triangle! (p [14.0 -8.0]) (p [19.0 0.0])
                        (p [14.0 8.0]) highlight)
    ;; turret ring, turret, hatch
    (let [[tx ty] (p [0.0 0.0])]
      (gfx/draw-ring! {:x tx :y ty :inner (* 7.5 s) :outer (* 8.5 s)
                       :start 0.0 :end 360.0 :segments 20 :color dark})
      (rl/draw-circle (int tx) (int ty) (float (* 8.0 s)) color)
      (let [[hx hy] (p [-2.0 0.0])]
        (rl/draw-circle (int hx) (int hy) (float (* 3.0 s)) dark)
        (rl/draw-circle (int hx) (int hy) (float (* 1.4 s)) highlight)))
    ;; barrel, muzzle brake and a thin highlight along the barrel
    (let [[bx by] (p [20.0 0.0])]
      (gfx/draw-rounded-box! {:x bx :y by :w (* 24.0 s) :h (* 5.0 s)
                              :angle a :radius (* 2.0 s) :color dark}))
    (let [[mx my] (p [33.0 0.0])]
      (gfx/draw-rounded-box! {:x mx :y my :w (* 5.0 s) :h (* 7.0 s)
                              :angle a :radius (* 2.0 s) :color dark}))
    (gfx/draw-segment! (p [9.0 -1.5]) (p [30.0 -1.5]) 1.0 highlight)
    (gfx/draw-segment! (p [-6.0 -5.0]) (p [-11.0 -13.0]) 1.0 dark)))

;; ---------------------------------------------------------------------------
;; Registry: one map, one dispatch function
;; ---------------------------------------------------------------------------

(def models
  {:bird-ball    draw-ball-bird!
   :bird-gull    draw-gull!
   :tank-simple  draw-simple-tank!
   :tank-detail  draw-detailed-tank!})

(defn model-names
  "Pure: stable order for error messages and the gallery labels."
  []
  [:bird-ball :bird-gull :tank-simple :tank-detail])

(defn draw!
  "Draw the named model with `ctx`, or throw a helpful error on a typo."
  [model ctx]
  (if-let [f (get models model)]
    (f ctx)
    (throw (ex-info "Unknown model" {:model model :known (model-names)}))))
