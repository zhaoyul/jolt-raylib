(ns l17-shapes
  "Lesson 17: 2D shapes showcase.

     jolt -m l17-shapes
     (require 'l17-shapes) (l17-shapes/start!) (l17-shapes/stop!)

   Nine scenes port the ideas of the upstream shapes examples: basic shapes,
   a generated colour palette, circle sectors, dashed lines, splines and
   polygons, collision testing, easing curves, particles and clocks. The pure
   geometry lives in `lesson.math`; the FFI struct plumbing lives in
   `lesson.draw`, so the scene functions stay readable in a REPL buffer."
  (:require [lesson.draw :as draw]
            [lesson.gfx :as gfx]
            [lesson.math :as m]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            [raylib.ffi :as rl]))

;; --- pure helpers -----------------------------------------------------------

(defn palette-cell
  "Pure: hue, saturation and lightness for one cell of the palette grid."
  [col row cols rows]
  [(double (* 360.0 (/ col cols)))
   (double (/ (- cols col) cols))
   (double (+ 0.15 (* 0.7 (/ (- rows row) rows))))])

(defn sector-angles
  "Pure: total sweep and start angle of an animated pie slice."
  [t]
  [(+ 40.0 (* 150.0 (m/pingpong t 4.0) 0.25))
   (* 90.0 (Math/sin (* 0.7 t)))])

(defn clock-hands
  "Pure: end points of hour/minute/second hands for a clock face at [cx cy]."
  [[cx cy] t]
  (let [second (* 6.0 (mod t 60.0))
        minute (* 0.1 second)
        hour (* 0.5 minute)]
    [(m/polar [cx cy] hour 42.0)
     (m/polar [cx cy] minute 66.0)
     (m/polar [cx cy] second 84.0)]))

(defn collides?
  "Pure from the caller's point of view: both Rectangles are written into
   storage we own before CheckCollisionRecs reads them by value."
  [[x y w h] [x2 y2 w2 h2]]
  (draw/with-rect [a [x y w h]]
    (draw/with-rect [b [x2 y2 w2 h2]]
      (rl/check-collision-recs a b))))

(defn- dashed-line!
  [[x1 y1] [x2 y2] dash gap color]
  (draw/with-v2-point [x1 y1]
                      (fn [a]
                        (draw/with-v2-point [x2 y2]
                                            (fn [b]
                                              (rl/draw-line-dashed a b (int dash) (int gap) color))))))

(defn- spline-points
  "Pure: a travelling closed-ish curve around the canvas centre."
  [t n]
  (mapv (fn [i]
          (let [a (* i (/ 360.0 n))]
            (m/polar [400.0 235.0] (+ a (* 20.0 t))
                     (+ 110.0 (* 70.0 (Math/sin (+ (* i 0.8) t)))))))
        (range n)))

;; --- scene drawing ----------------------------------------------------------

(defn draw-basic-shapes!
  [{:keys [t]}]
  (rl/draw-text "rectangles, circles, triangles and polygons" 20 50 18 rl/DARKGRAY)
  (rl/draw-rectangle 60 100 160 90 rl/SKYBLUE)
  (rl/draw-rectangle-lines 60 100 160 90 rl/BLUE)
  (draw/with-rect [r [250 100 160 90]]
    (rl/draw-rectangle-rounded-lines r 0.25 12 rl/ORANGE))
  (draw/draw-gradient-rect! 440 100 160 90 rl/RED rl/GREEN rl/BLUE rl/YELLOW)
  (rl/draw-circle 140 280 45.0 rl/RED)
  (rl/draw-circle-lines 140 280 55.0 rl/DARKRED)
  (draw/with-v2-point [330 280]
                        (fn [p] (rl/draw-circle-gradient p 45.0 rl/YELLOW rl/ORANGE)))
  (draw/draw-poly-lines! 560 280 6 52.0 (* 30.0 t) rl/PURPLE)
  (draw/with-v2-point [120 390]
                      (fn [a]
                        (draw/with-v2-point [300 360]
                                            (fn [b]
                                              (draw/with-v2-point [210 410]
                                                                  (fn [c]
                                                                    (rl/draw-triangle-lines a b c rl/GREEN)))))))
  (rl/draw-text "DrawRectangle / DrawCircle / DrawPolyLines / gradient fill"
                20 425 16 rl/GRAY))

(defn draw-palette!
  [_]
  (rl/draw-text "HSL palette: 12 hues x 5 lightness steps" 20 50 18 rl/DARKGRAY)
  (dotimes [col 12]
    (dotimes [row 5]
      (let [[h s l] (palette-cell col row 12 5)
            x (+ 40 (* col 62))
            y (+ 90 (* row 62))]
        (rl/draw-rectangle x y 56 56 (m/hsl->rgba h s l))
        (rl/draw-text (str col) (+ x 4) (+ y 4) 12 rl/DARKGRAY))))
  (rl/draw-text "edit palette-cell in the REPL while paused" 40 420 16 rl/GRAY))

(defn draw-sectors!
  [{:keys [t]}]
  (let [[sweep start] (sector-angles t)]
    (rl/draw-text "circle sectors + ring outlines" 20 50 18 rl/DARKGRAY)
    (draw/with-v2-point [400 235]
                        (fn [c]
                          (rl/draw-circle-sector-lines c (float sweep)
                                                       (float start) (+ start sweep)
                                                       1 rl/DARKBLUE)
                          (rl/draw-circle-sector c (float sweep)
                                                 (float start) (+ start sweep)
                                                 1 (m/with-alpha rl/ORANGE 0.7))
                          (rl/draw-ring-lines c 120.0 130.0 0.0 360.0 96 rl/RED)))
    (rl/draw-text (str "sweep " (int sweep) " deg   start " (int start) " deg")
                  20 440 16 rl/GRAY)))

(defn draw-dashed!
  [{:keys [t]}]
  (rl/draw-text "DrawLineDashed: dash length and gap (raylib 6.0)" 20 50 18 rl/DARKGRAY)
  (dashed-line! [80 120] [720 120] 18.0 10.0 rl/RED)
  (dashed-line! [80 180] [720 180] 8.0 16.0 rl/BLUE)
  (dashed-line! [400 220] [400 400] 24.0 12.0 rl/GREEN)
  (dotimes [i 12]
    (let [y (+ 260 (* i 14))]
      (dashed-line! [80 y] [(+ 300 (* 300.0 (m/pingpong t 3.0) 0.5)) y]
                    6.0 6.0 (m/rainbow i 12.0)))))

(defn draw-splines!
  [{:keys [t params]}]
  (let [pts (spline-points t (m/clamp (int (:count params)) 3 16))]
    (rl/draw-text "splines and polygons from one point vector" 20 50 18 rl/DARKGRAY)
    (draw/draw-spline! :catmull-rom pts 4.0 rl/ORANGE)
    (draw/draw-spline! :bezier-cubic (mapv reverse pts) 2.0 rl/PURPLE)
    (doseq [[i [x y]] (map-indexed vector pts)]
      (rl/draw-circle (int x) (int y) 7.0 (m/rainbow i 8.0)))
    (rl/draw-text (str "points " (count pts) "   Q/E in nREPL: change via :count")
                  20 440 16 rl/GRAY)))

(defn update-splines
  [state _]
  (let [n (m/clamp (int (:count (:params state))) 3 16)]
    (assoc state :params {:count n})))

(defn draw-collisions!
  [{:keys [t]}]
  (let [[mx my] (gfx/mouse-pos)
        mouse-rec [(- mx 35.0) (- my 25.0) 70.0 50.0]]
    (rl/draw-text "CheckCollisionRecs: move the mouse over the grid" 20 50 18 rl/DARKGRAY)
    (dotimes [row 4]
      (dotimes [col 8]
        (let [rec [(+ 50.0 (* col 90.0)) (+ 100.0 (* row 85.0)) 80.0 70.0]
              hit? (collides? rec mouse-rec)]
          (rl/draw-rectangle (int (nth rec 0)) (int (nth rec 1))
                             (int (nth rec 2)) (int (nth rec 3))
                             (if hit? rl/RED rl/LIGHTGRAY))
          (rl/draw-text (str col "," row)
                        (+ 60.0 (* col 90.0)) (+ 122.0 (* row 85.0)) 14
                        (if hit? rl/WHITE rl/DARKGRAY)))))
    (rl/draw-circle (int mx) (int my) (float (+ 35.0 (* 8.0 (Math/sin (* 5.0 t)))))
                    (m/with-alpha rl/BLUE 0.25))))

(defn- easing-ball
  "Pure: one ball's x position on a normalized easing lane."
  [kind t index]
  (let [phase (m/fract (+ t (* index 0.18)))
        eased ((m/easing kind) phase)]
    [(+ 100.0 (* 600.0 eased)) (+ 130.0 (* index 42.0))]))

(defn draw-easings!
  [{:keys [t]}]
  (rl/draw-text "easings: same phase, different motion curves" 20 50 18 rl/DARKGRAY)
  (doseq [[i kind] (map-indexed vector [:linear :in-out-sine :out-back
                                        :out-elastic :out-bounce])]
    (rl/draw-line 100 (+ 110 (* i 42)) 700 (+ 110 (* i 42)) rl/LIGHTGRAY)
    (let [[x y] (easing-ball kind t i)]
      (rl/draw-circle (int x) (int y) 12.0 (m/rainbow i 5.0)))
    (rl/draw-text (name kind) 20 (+ 102 (* i 42)) 14 rl/DARKGRAY))
  (rl/draw-text "curves live in lesson.math/easings" 20 390 16 rl/GRAY))

(defn- burst
  "Pure: a fresh particle burst around one point."
  [x y n color]
  (mapv (fn [i]
          (let [a (* i (/ 360.0 n))]
            (m/spawn-particle x y (* 160.0 (Math/cos (m/deg->rad a)))
                              (* 160.0 (Math/sin (m/deg->rad a)))
                              (+ 0.5 (m/hash2 i x)) color)))
        (range n)))

(defn update-particles
  [state dt]
  (let [p (:params state)
        [mx my] (gfx/mouse-pos)
        born (if (or (rl/is-mouse-button-pressed rl/MOUSE-LEFT)
                     (rl/is-key-pressed rl/KEY-SPACE))
               (burst mx my (m/clamp (:count p) 4 40) (m/rainbow (:t state) 3.0))
               [])
        next-particles (m/step-particles (into (:particles p) born)
                                        dt 180.0 [800.0 450.0] 0.4)]
    (assoc state :params (assoc p :particles (vec next-particles)))))

(defn draw-particles!
  [{:keys [params]}]
  (rl/draw-text "particles: SPACE/click for a burst; physics is in lesson.math"
                20 50 18 rl/DARKGRAY)
  (doseq [p (:particles params)]
    (rl/draw-circle (int (:x p)) (int (:y p)) 4.0 (m/particle-alpha p)))
  (rl/draw-text (str "alive " (count (:particles params))) 20 425 16 rl/GRAY))

(defn draw-clocks!
  [{:keys [t]}]
  (rl/draw-text "clock faces: polar coordinates and pure hand endpoints"
                20 50 18 rl/DARKGRAY)
  (doseq [[i center] (map-indexed vector [[190.0 200.0] [400.0 200.0] [610.0 200.0]])]
    (let [local (+ t (* i 7.0))
          [hour minute second] (clock-hands center local)]
      (rl/draw-circle (int (first center)) (int (second center)) 96.0 rl/RAYWHITE)
      (rl/draw-circle-lines (int (first center)) (int (second center)) 96.0 rl/DARKGRAY)
      (dotimes [k 12]
        (let [[tick-x tick-y] (m/polar center (* k 30.0) 86.0)]
          (rl/draw-circle (int tick-x) (int tick-y) 3.0 rl/GRAY)))
      (rl/draw-line (int (first center)) (int (second center))
                    (int (first hour)) (int (second hour)) 8 rl/DARKGRAY)
      (rl/draw-line (int (first center)) (int (second center))
                    (int (first minute)) (int (second minute)) 5 rl/BLUE)
      (rl/draw-line (int (first center)) (int (second center))
                    (int (first second)) (int (second second)) 2 rl/RED)))
  (rl/draw-text "one pure function, three different times" 20 425 16 rl/GRAY))

(def scenes
  [{:name "basic shapes" :source "shapes/shapes_basic_shapes"
    :params {} :draw draw-basic-shapes!}
   {:name "palette" :source "shapes/shapes_colors_palette"
    :params {} :draw draw-palette!}
   {:name "sectors" :source "shapes/shapes_circle_sector_drawing"
    :params {} :draw draw-sectors!}
   {:name "dashed" :source "shapes/shapes_dashed_line"
    :params {} :draw draw-dashed!}
   {:name "splines" :source "shapes/shapes_splines_drawing"
    :params {:count 8} :update update-splines :draw draw-splines!}
   {:name "collisions" :source "shapes/shapes_collision_area"
    :params {} :draw draw-collisions!}
   {:name "easings" :source "shapes/shapes_easings_ball"
    :params {} :draw draw-easings!}
   {:name "particles" :source "shapes/shapes_simple_particles"
    :params {:count 16 :particles []}
    :update update-particles :draw draw-particles!}
   {:name "clocks" :source "shapes/shapes_clock_of_clocks"
    :params {} :draw draw-clocks!}])

(showcase/defshowcase :l17
  {:title "Jolt + raylib - L17 shapes showcase"
   :background rl/RAYWHITE
   :footer "1-9: scene   [ ]: cycle   SPACE/click: particles   P: pause"})

(comment
  (start!)
  (stop!)
  (rt/pause!)
  (showcase/select! 7)
  (showcase/params! assoc :count 32)
  (rt/resume!))
