(ns l07-paint
  "Lesson 7: mouse input, wheel, window state and 2D line primitives.

    jolt -m l07-paint

    (require 'l07-paint)
    (l07-paint/start!)     ; future returns immediately
    (l07-paint/stop!)

  Drag the left mouse button to paint, wheel to resize the brush, 1..6 to pick
  a color, C to clear, F for fullscreen, S to save paint.png. Each stroke
  stores a packed `:color` (not the palette index).

  Homework: Z undoes the last stroke; right-click erases nearby strokes;
  check `append-stroke` in the REPL returns `:color`."
  (:require [jolt.ffi :as ffi]
            [lesson.gfx :as gfx]
            [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def palette
  [rl/BLACK rl/RED rl/BLUE rl/GREEN rl/ORANGE rl/MAGENTA])
(def digit-keys [49 50 51 52 53 54])

(def initial-state
  {:strokes [] :size 6.0 :color 0 :last nil})

(defn clamp
  [v lo hi]
  (max lo (min hi v)))

(defn append-stroke
  "Pure: append one segment to the drawing."
  [strokes x1 y1 x2 y2 size color]
  (conj strokes {:x1 x1 :y1 y1 :x2 x2 :y2 y2 :size size :color color}))

(defn pick-color
  "Pure: which palette slot the pressed digit selects."
  [color digit-down?]
  (if digit-down? color nil))

(defn update-state!
  [s _]
  (let [m (gfx/mouse-pos)
        size (clamp (+ (:size s) (double (rl/get-mouse-wheel-move))) 1.0 40.0)
        chosen (pick-color (:color s)
                           (some (fn [[idx key]]
                                   (when (rl/is-key-pressed key) idx))
                                 (map-indexed vector digit-keys)))
        color (or chosen (:color s))
        s (assoc s :size size :color color)
        s (if (rl/is-key-pressed rl/KEY-C) (assoc s :strokes [] :last nil) s)
        s (if (rl/is-key-pressed rl/KEY-S)
            (do (rl/take-screenshot "paint.png") s)
            s)]
    (if (rl/is-mouse-button-down rl/MOUSE-LEFT)
      (let [last (:last s)]
        (-> s
            (assoc :last m)
            (update :strokes
                    (if last
                      #(append-stroke %
                                      (:x last) (:y last) (:x m) (:y m)
                                      size (nth palette color))
                      identity))))
      (assoc s :last nil))))

(defn draw!
  [{:keys [strokes size color]}]
  (rl/clear-background rl/WHITE)
  (doseq [{:keys [x1 y1 x2 y2 size] stroke-color :color} strokes]
    (ffi/with-layout [a rl/vector2-layout]
      (ffi/with-layout [b rl/vector2-layout]
        (ffi/write-field a rl/vector2-layout :x (float x1))
        (ffi/write-field a rl/vector2-layout :y (float y1))
        (ffi/write-field b rl/vector2-layout :x (float x2))
        (ffi/write-field b rl/vector2-layout :y (float y2))
        (rl/draw-line-ex a b (float size) (long stroke-color)))))
  (let [m (gfx/mouse-pos)]
    (rl/draw-circle-lines (int (:x m)) (int (:y m)) (float size)
                          (nth palette color)))
  (rl/draw-text (str "size " (int size) "   color " (inc color)
                     "   fps " (rl/get-fps))
                20 20 20 rl/DARKGRAY))

(runtime/deflesson :l07
  {:title "Jolt + raylib - lesson 7"
   :initial-state initial-state
   :update update-state!
   :draw draw!
   :footer "drag: paint   wheel: size   1-6: color   C: clear   S: screenshot"})
