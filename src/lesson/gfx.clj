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

(defn draw-arrow!
  "Line plus triangular head, used by the tank. `angle` is degrees, 0 = right."
  [x y angle len color]
  (let [rad (/ (* angle Math/PI) 180.0)
        ex (+ x (* len (Math/cos rad)))
        ey (+ y (* len (Math/sin rad)))
        back (fn [offset]
               [(float (- ex (* 12.0 (Math/cos (+ rad offset)))))
                (float (- ey (* 12.0 (Math/sin (+ rad offset)))))])]
    (rl/draw-line (int x) (int y) (int ex) (int ey) color)
    (ffi/with-layout [a rl/vector2-layout]
      (ffi/with-layout [b rl/vector2-layout]
        (ffi/with-layout [tip rl/vector2-layout]
          (let [[ax ay] (back 0.55)
                [bx by] (back -0.55)]
            (ffi/write-field a rl/vector2-layout :x ax)
            (ffi/write-field a rl/vector2-layout :y ay)
            (ffi/write-field b rl/vector2-layout :x bx)
            (ffi/write-field b rl/vector2-layout :y by)
            (ffi/write-field tip rl/vector2-layout :x (float ex))
            (ffi/write-field tip rl/vector2-layout :y (float ey))
            (rl/draw-triangle a b tip color)))))))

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
