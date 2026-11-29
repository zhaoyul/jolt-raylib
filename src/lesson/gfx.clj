(ns lesson.gfx
  "Small drawing helpers shared by the grid games. Only `cell-rect` is pure;
   the `!` functions must run on the game thread, inside Begin/EndDrawing."
  (:require [jolt.ffi :as ffi]
            [lesson.viewport :as viewport]
            [raylib.ffi :as rl]))

(defn cell-rect
  "Pure pixel rectangle for a grid cell, as a plain map."
  [col row cell ox oy]
  {:x (+ ox (* col cell))
   :y (+ oy (* row cell))
   :w cell
   :h cell})

(defn draw-board!
  "Checkerboard background plus grid lines. `cell` is the square size."
  [cols rows cell ox oy even-color odd-color]
  (dotimes [r rows]
    (dotimes [c cols]
      (let [{:keys [x y w h]} (cell-rect c r cell ox oy)]
        (rl/draw-rectangle x y w h
                           (if (even? (+ r c)) even-color odd-color)))))
  (dotimes [c (inc cols)]
    (let [x (+ ox (* c cell))]
      (rl/draw-line x oy x (+ oy (* rows cell)) rl/GRAY)))
  (dotimes [r (inc rows)]
    (let [y (+ oy (* r cell))]
      (rl/draw-line ox y (+ ox (* cols cell)) y rl/GRAY))))

 (defn draw-cells!
  "Fill every [col row] in `cells`, with a one-pixel inset."
  [cells cell ox oy color]
  (doseq [[c r] cells]
    (let [{:keys [x y w h]} (cell-rect c r cell ox oy)]
      (rl/draw-rectangle (inc x) (inc y) (- w 2) (- h 2) color))))

(defn draw-rounded-cell!
  "One grid cell via DrawRectangleRounded (by-value Rectangle). `roundness`
   is 0..1. Used by L08 (snake head) and L09 (falling piece) so those game
   lessons still touch FFI after the logic has gone pure."
  [col row cell ox oy roundness color]
  (let [{:keys [x y w h]} (cell-rect col row cell ox oy)]
    (ffi/with-layout [r rl/rectangle-layout]
      (ffi/write-field r rl/rectangle-layout :x (float (inc x)))
      (ffi/write-field r rl/rectangle-layout :y (float (inc y)))
      (ffi/write-field r rl/rectangle-layout :width (float (- w 2)))
      (ffi/write-field r rl/rectangle-layout :height (float (- h 2)))
      (rl/draw-rectangle-rounded r (float roundness) 6 color))))

(defn point-on-ray
  "Pure: the end of a ray from [x y], `len` pixels at `angle` degrees.
   0 degrees points right, matching raylib's screen coordinates."
  [x y angle len]
  (let [rad (/ (* (double angle) Math/PI) 180.0)]
    [(+ (double x) (* (double len) (Math/cos rad)))
     (+ (double y) (* (double len) (Math/sin rad)))]))

(defn fill-circle!
  "Filled circle with a float centre (DrawCircleV). Small features stay round
   instead of snapping to integer pixels."
  [x y r color]
  (ffi/with-layout [p rl/vector2-layout]
    (ffi/write-field p rl/vector2-layout :x (float x))
    (ffi/write-field p rl/vector2-layout :y (float y))
    (rl/draw-circle-v p (float r) color)))

(defn draw-triangle!
  "Filled triangle from three plain [x y] points. The Vector2 structs stay in
   this one place so callers never see `ffi/with-layout`."
  [[ax ay] [bx by] [cx cy] color]
  (ffi/with-layout [a rl/vector2-layout]
    (ffi/with-layout [b rl/vector2-layout]
      (ffi/with-layout [c rl/vector2-layout]
        (ffi/write-field a rl/vector2-layout :x (float ax))
        (ffi/write-field a rl/vector2-layout :y (float ay))
        (ffi/write-field b rl/vector2-layout :x (float bx))
        (ffi/write-field b rl/vector2-layout :y (float by))
        (ffi/write-field c rl/vector2-layout :x (float cx))
        (ffi/write-field c rl/vector2-layout :y (float cy))
        (rl/draw-triangle a b c color)))))

(defn draw-segment!
  "Float line with an explicit thickness: DrawLineEx instead of DrawLine."
  [[ax ay] [bx by] thickness color]
  (ffi/with-layout [a rl/vector2-layout]
    (ffi/with-layout [b rl/vector2-layout]
      (ffi/write-field a rl/vector2-layout :x (float ax))
      (ffi/write-field a rl/vector2-layout :y (float ay))
      (ffi/write-field b rl/vector2-layout :x (float bx))
      (ffi/write-field b rl/vector2-layout :y (float by))
      (rl/draw-line-ex a b (float thickness) color))))

(defn draw-rotated-rect!
  "Rectangle centred at [x y], optionally shifted by `offset`, rotated
   `angle` degrees around `pivot`. `pivot` is relative to the rectangle's
   top-left and defaults to its centre; `offset` lets a barrel extend from
   [x y] while still pivoting there."
  [{:keys [x y w h angle color pivot offset]}]
  (let [[ox oy] (or offset [0.0 0.0])
        [px py] (or pivot [(/ (double w) 2.0) (/ (double h) 2.0)])
        cx (+ (double x) (double ox))
        cy (+ (double y) (double oy))]
    (ffi/with-layout [rec rl/rectangle-layout]
      (ffi/with-layout [origin rl/vector2-layout]
        (ffi/write-field rec rl/rectangle-layout :x (float (- cx (/ w 2.0))))
        (ffi/write-field rec rl/rectangle-layout :y (float (- cy (/ h 2.0))))
        (ffi/write-field rec rl/rectangle-layout :width (float w))
        (ffi/write-field rec rl/rectangle-layout :height (float h))
        (ffi/write-field origin rl/vector2-layout :x (float px))
        (ffi/write-field origin rl/vector2-layout :y (float py))
        (rl/draw-rectangle-pro rec origin (float angle) color)))))

(defn rotate-point
  "Pure: rotate a local offset [lx ly] by degrees, then add to [x y].
   This lets a model describe its parts in its own coordinates (forward = +x)
   and still draw them at any angle."
  [x y angle [lx ly]]
  (let [rad (/ (* (double angle) Math/PI) 180.0)
        c (Math/cos rad)
        s (Math/sin rad)]
    [(+ (double x) (- (* (double lx) c) (* (double ly) s)))
     (+ (double y) (* (double lx) s) (* (double ly) c))]))

(defn draw-rounded-box!
  "Rotated rectangle with soft corners. DrawRectangleRounded is axis-aligned,
   so we overlap two rotated rectangles and add a disc at each corner. The
   helper keeps that trick out of the models."
  [{:keys [x y w h angle radius color]}]
  (let [r (min (double (or radius 0.0)) (/ (double w) 2.0) (/ (double h) 2.0))
        hw (- (/ (double w) 2.0) r)
        hh (- (/ (double h) 2.0) r)]
    (draw-rotated-rect! {:x x :y y :w (- w (* 2.0 r)) :h h :angle angle :color color})
    (draw-rotated-rect! {:x x :y y :w w :h (- h (* 2.0 r)) :angle angle :color color})
    (doseq [[lx ly] [[(- hw) (- hh)] [hw (- hh)] [(- hw) hh] [hw hh]]]
      (let [[px py] (rotate-point x y angle [lx ly])]
        (rl/draw-circle (int px) (int py) (float r) color)))))

(defn draw-ring!
  "Ring around [x y]; angles are degrees, 0..360 gives a full outline."
  [{:keys [x y inner outer start end segments color]}]
  (ffi/with-layout [c rl/vector2-layout]
    (ffi/write-field c rl/vector2-layout :x (float x))
    (ffi/write-field c rl/vector2-layout :y (float y))
    (rl/draw-ring c (float inner) (float outer)
                  (float start) (float end) (int segments) color)))

(defn draw-arrow!
  "Line plus triangular head, used by the simple tank. `angle` is degrees,
   0 = right. Built from the three helpers above to show how they compose."
  [x y angle len color]
  (let [rad (/ (* (double angle) Math/PI) 180.0)
        [ex ey] (point-on-ray x y angle len)
        back (fn [offset]
               [(float (- ex (* 12.0 (Math/cos (+ rad offset)))))
                (float (- ey (* 12.0 (Math/sin (+ rad offset)))))])]
    (draw-segment! [x y] [ex ey] 1.0 color)
    (draw-triangle! (back 0.55) (back -0.55) [ex ey] color)))

(defn mouse-pos
  "GetMousePosition returns a Vector2 struct in physical window pixels. Map it
   back to the virtual canvas so painting and HUD cursors still line up when
   fullscreen is scaled and letterboxed."
  []
  (ffi/with-layout [p rl/vector2-layout]
    (rl/get-mouse-position p)
    (viewport/to-virtual (ffi/read-field p rl/vector2-layout :x)
                         (ffi/read-field p rl/vector2-layout :y))))

(defn draw-centered!
  [text y size color]
  (let [w (rl/measure-text text size)]
    (rl/draw-text text
                  (int (/ (- (rl/get-screen-width) w) 2.0))
                  (int y) size color)))
