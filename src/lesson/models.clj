(ns lesson.models
  "Swappable visual models for the game lessons.

   A model is just a function of one plain map, e.g.

     {:x 160.0 :y 200.0 :angle 0.0 :phase 0.42 :scale 1.0 :v 0.0 :color rl/YELLOW}

   Drawing stays out of the lessons: L10 and L11 pick a model from `models`,
   the gallery in L12 shows every model on its own. Animation comes from
   `:phase` (elapsed seconds) and `:v` (vertical speed) supplied by the game;
   a model stores no state, so `step-world` stays pure.

   Models describe their parts in local coordinates (forward = +x) and use
   `lesson.gfx/rotate-point` to place them.

   These functions are only safe inside Begin/EndDrawing, because they call
   raylib. The small helpers (`gull-wing-angle`, `tilt-deg`, `models`) are
   pure and tested."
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

(defn tilt-deg
  "Pure: nose-down tilt in degrees from vertical speed. Positive `v` is
   falling (screen y grows downward), which rotates the bird clockwise."
  [v]
  (max -40.0 (min 48.0 (* (double (or v 0.0)) 0.09))))

;; Grey-backed gull: white belly, dark primaries, orange bill.
(def gull-body (rl/rgba 210 220 230 255))
(def gull-back (rl/rgba 168 184 198 255))
(def gull-belly (rl/rgba 248 250 252 255))
(def gull-outline (rl/rgba 90 104 118 255))
(def gull-wing (rl/rgba 236 242 247 255))
(def gull-wing-far (rl/rgba 150 164 178 255))
(def gull-wing-tip (rl/rgba 48 58 70 255))
(def gull-beak (rl/rgba 255 158 36 255))
(def gull-beak-lower (rl/rgba 220 110 24 255))

;; ---------------------------------------------------------------------------
;; Birds
;; ---------------------------------------------------------------------------

(defn draw-ball-bird!
  "The original L10 bird: a seven-sided polygon. Kept so students can compare
   'good enough placeholder' with the gull below. A tiny beak and eye make
   the facing direction obvious."
  [{:keys [x y color radius v]}]
  (let [r (float (or radius 12.0))
        tilt (tilt-deg v)
        p (fn [lx ly] (gfx/rotate-point x y tilt [lx ly]))]
    (ffi/with-layout [c rl/vector2-layout]
      (ffi/write-field c rl/vector2-layout :x (float x))
      (ffi/write-field c rl/vector2-layout :y (float y))
      (rl/draw-poly c 7 r (float tilt) (or color rl/YELLOW)))
    (gfx/draw-triangle! (p (* r 0.45) (* r -0.22))
                        (p (* r 1.35) 0.0)
                        (p (* r 0.45) (* r 0.28))
                        (rl/rgba 255 150 40 255))
    (let [[ex ey] (p (* r 0.2) (* r -0.32))]
      (gfx/fill-circle! ex ey (* r 0.2) rl/BLACK)
      (gfx/fill-circle! (+ ex (* r 0.07)) (- ey (* r 0.07)) (* r 0.07) rl/WHITE))))

(defn- draw-gull-wing!
  "Side-view wing: a tapered triangle whose tip flaps in Y around `shoulder`."
  [p shoulder-local tip-y color tip-color]
  (let [root-a (p (mapv + shoulder-local [-3.0 1.5]))
        root-b (p (mapv + shoulder-local [7.0 1.0]))
        tip (p (mapv + shoulder-local [4.0 tip-y]))
        primary (p (mapv + shoulder-local [9.0 (* 0.55 tip-y)]))]
    (gfx/draw-triangle! root-a root-b tip color)
    (gfx/draw-triangle! root-b tip primary tip-color)))

(defn draw-gull!
  "Side-view gull that still reads at Flappy's 12px radius: a tilted capsule
   body, one flapping wing, a wedge tail, an orange bill and a large eye.
   `:v` (px/s, down positive) pitches the whole bird; `:phase` flaps the wing."
  [{:keys [x y phase color scale radius v]
    :or {phase 0.0 scale 1.0 radius 12.0 v 0.0 color gull-body}}]
  (let [s (double (* (double scale) (/ (double radius) 12.0)))
        tilt (tilt-deg v)
        p (fn [[lx ly]] (gfx/rotate-point x y tilt [(* lx s) (* ly s)]))
        up (gull-wing-angle phase)
        ;; +38° lift -> tip at local y -11 (screen up). Cosine keeps a nice arc.
        tip-y (* -11.0 (/ up 38.0))]
    ;; far wing first so the body occludes it
    (draw-gull-wing! p [-1.0 2.0] (* 0.75 tip-y) gull-wing-far gull-wing-tip)
    ;; tail fan
    (gfx/draw-triangle! (p [-11.0 0.0]) (p [-22.0 -7.0]) (p [-16.0 0.5]) gull-back)
    (gfx/draw-triangle! (p [-11.0 0.0]) (p [-21.0 6.0]) (p [-16.0 1.5]) gull-wing-far)
    ;; body capsule + belly
    (gfx/draw-rounded-box! {:x x :y y :w (* 26.0 s) :h (* 15.0 s)
                            :angle tilt :radius (* 7.5 s) :color color})
    (let [[bx by] (p [1.0 3.0])]
      (gfx/draw-rounded-box! {:x bx :y by :w (* 16.0 s) :h (* 8.0 s)
                              :angle tilt :radius (* 4.0 s) :color gull-belly}))
    ;; head
    (let [[hx hy] (p [10.0 -2.5])]
      (gfx/fill-circle! hx hy (* 5.8 s) color))
    ;; bill: upper mandible + darker lower
    (gfx/draw-triangle! (p [14.0 -4.2]) (p [25.0 -1.2]) (p [14.0 0.4]) gull-beak)
    (gfx/draw-triangle! (p [14.0 0.0]) (p [22.5 1.8]) (p [14.0 2.6]) gull-beak-lower)
    ;; eye
    (let [[ex ey] (p [11.5 -4.2])]
      (gfx/fill-circle! ex ey (* 2.3 s) rl/WHITE)
      (gfx/fill-circle! (+ ex (* 0.35 s)) ey (* 1.45 s) rl/BLACK)
      (gfx/fill-circle! (+ ex (* 0.7 s)) (- ey (* 0.55 s)) (* 0.55 s) rl/WHITE))
    ;; near wing on top
    (draw-gull-wing! p [0.0 0.5] tip-y gull-wing gull-wing-tip)))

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
  "Top-down tank with a readable silhouette at game scale (~28px hitbox):
   dark tracks, four road wheels a side, a coloured hull and turret, a
   barrel with a muzzle brake. Local +x is forward, matching `:angle`."
  [{:keys [x y angle color scale]
    :or {angle 0.0 scale 1.0 color rl/BLUE}}]
  (let [s (double scale)
        a (double angle)
        p (fn [[lx ly]] (gfx/rotate-point x y a [(* lx s) (* ly s)]))
        rubber (rl/rgba 32 34 32 255)
        steel (rl/rgba 58 62 58 255)
        wheel (rl/rgba 86 90 84 255)
        rim (rl/rgba 22 24 22 255)
        barrel (rl/rgba 28 30 28 255)
        hatch (rl/rgba 18 20 18 255)
        hull-shade (rl/rgba 16 18 20 255)]
    ;; tracks (drawn first, wider than the hull)
    (doseq [side [-1.0 1.0]]
      (let [[tx ty] (p [0.0 (* 12.0 side)])]
        (gfx/draw-rotated-rect! {:x tx :y ty :w (* 36.0 s) :h (* 9.0 s)
                                 :angle a :color rubber})
        (gfx/draw-rotated-rect! {:x tx :y ty :w (* 32.0 s) :h (* 4.0 s)
                                 :angle a :color steel}))
      (doseq [i (range 4)]
        (let [[wx wy] (p [(+ -12.0 (* 8.0 i)) (* 12.0 side)])]
          (gfx/fill-circle! wx wy (* 3.6 s) rim)
          (gfx/fill-circle! wx wy (* 2.4 s) wheel))))
    ;; hull: dark under-plate then body colour
    (gfx/draw-rotated-rect! {:x x :y y :w (* 28.0 s) :h (* 18.0 s)
                             :angle a :color hull-shade})
    (gfx/draw-rotated-rect! {:x x :y y :w (* 26.0 s) :h (* 16.0 s)
                             :angle a :color color})
    ;; sloped front (darker chevron pointing forward)
    (gfx/draw-triangle! (p [8.0 -7.0]) (p [15.5 0.0]) (p [8.0 7.0]) hull-shade)
    ;; turret
    (let [[tx ty] (p [2.0 0.0])]
      (gfx/fill-circle! tx ty (* 8.6 s) hull-shade)
      (gfx/fill-circle! tx ty (* 7.6 s) color)
      (let [[hx hy] (p [0.5 0.0])]
        (gfx/fill-circle! hx hy (* 3.0 s) hatch)
        (gfx/fill-circle! (+ hx (* 0.8 s)) (- hy (* 0.8 s)) (* 0.9 s)
                          (rl/rgba 255 255 255 70))))
    ;; barrel + muzzle brake, pivoted on the turret
    (let [[bx by] (p [16.0 0.0])]
      (gfx/draw-rotated-rect! {:x bx :y by :w (* 20.0 s) :h (* 3.6 s)
                               :angle a :color barrel}))
    (let [[mx my] (p [27.0 0.0])]
      (gfx/draw-rotated-rect! {:x mx :y my :w (* 5.0 s) :h (* 6.2 s)
                               :angle a :color barrel}))
    ;; antenna
    (gfx/draw-segment! (p [-1.0 -4.0]) (p [-4.0 -13.0]) 1.4 hatch)))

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
