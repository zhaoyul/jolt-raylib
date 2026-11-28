(ns lesson.draw
  "Struct-by-value helpers for the showcase lessons.

   raylib's 2D/3D drawing API is full of Vector2, Vector3, Rectangle, Texture2D
   and Camera3D values. jolt.ffi needs a destination pointer for each one, so
   the `with-*` macros here allocate and initialise those structs and keep the
   `ffi/write-field` noise out of the lesson files. Every macro takes plain
   Clojure numbers, and every C `float` field is cast with `(float ...)`.

   The macros use a `let`-style shape, e.g. (with-v2 [p [x y]] ...), so
   clj-kondo can see the body bindings. For values that are not plain symbols,
   the `draw-*` helper functions below are easier: they take a vector such as
   [x y z] and own the whole FFI call."
  (:require [jolt.ffi :as ffi]
            [raylib.ffi :as rl]))

(defn write-v2!
  [p x y]
  (ffi/write-field p rl/vector2-layout :x (float x))
  (ffi/write-field p rl/vector2-layout :y (float y))
  p)

(defn write-v3!
  [p x y z]
  (ffi/write-field p rl/vector3-layout :x (float x))
  (ffi/write-field p rl/vector3-layout :y (float y))
  (ffi/write-field p rl/vector3-layout :z (float z))
  p)

(defn write-rect!
  [p x y w h]
  (ffi/write-field p rl/rectangle-layout :x (float x))
  (ffi/write-field p rl/rectangle-layout :y (float y))
  (ffi/write-field p rl/rectangle-layout :width (float w))
  (ffi/write-field p rl/rectangle-layout :height (float h))
  p)

(defn write-camera!
  [cam [px py pz] [tx ty tz] [ux uy uz] fovy projection]
  (ffi/write-field cam rl/camera3d-layout [:position :x] (float px))
  (ffi/write-field cam rl/camera3d-layout [:position :y] (float py))
  (ffi/write-field cam rl/camera3d-layout [:position :z] (float pz))
  (ffi/write-field cam rl/camera3d-layout [:target :x] (float tx))
  (ffi/write-field cam rl/camera3d-layout [:target :y] (float ty))
  (ffi/write-field cam rl/camera3d-layout [:target :z] (float tz))
  (ffi/write-field cam rl/camera3d-layout [:up :x] (float ux))
  (ffi/write-field cam rl/camera3d-layout [:up :y] (float uy))
  (ffi/write-field cam rl/camera3d-layout [:up :z] (float uz))
  (ffi/write-field cam rl/camera3d-layout :fovy (float fovy))
  (ffi/write-field cam rl/camera3d-layout :projection (int projection))
  cam)

(defn write-texture!
  [tex {:keys [id width height mipmaps format]}]
  (ffi/write-field tex rl/texture-layout :id (int id))
  (ffi/write-field tex rl/texture-layout :width (int width))
  (ffi/write-field tex rl/texture-layout :height (int height))
  (ffi/write-field tex rl/texture-layout :mipmaps (int (or mipmaps 1)))
  (ffi/write-field tex rl/texture-layout :format (int (or format rl/PIXELFORMAT-R8G8B8A8)))
  tex)

(defmacro with-v2
  "Bind `p` to an initialised Vector2: (with-v2 [p [x y]] ...)."
  [[p [x y]] & body]
  `(ffi/with-layout [~p rl/vector2-layout]
     (write-v2! ~p ~x ~y)
     ~@body))

(defmacro with-v3
  "Bind `p` to an initialised Vector3: (with-v3 [p [x y z]] ...)."
  [[p [x y z]] & body]
  `(ffi/with-layout [~p rl/vector3-layout]
     (write-v3! ~p ~x ~y ~z)
     ~@body))

(defmacro with-rect
  "Bind `p` to an initialised Rectangle: (with-rect [p [x y w h]] ...)."
  [[p [x y w h]] & body]
  `(ffi/with-layout [~p rl/rectangle-layout]
     (write-rect! ~p ~x ~y ~w ~h)
     ~@body))

(defmacro with-camera
  "Bind `cam` to an initialised Camera3D."
  [[cam [position target up fovy projection]] & body]
  `(ffi/with-layout [~cam rl/camera3d-layout]
     (write-camera! ~cam ~position ~target ~up ~fovy ~projection)
     ~@body))

(defmacro with-texture
  "Bind `tex` to an initialised Texture2D descriptor for the body."
  [[tex descriptor] & body]
  `(ffi/with-layout [~tex rl/texture-layout]
     (write-texture! ~tex ~descriptor)
     ~@body))

;; --- vector-valued convenience functions -----------------------------------
;;
;; These are the counterpart of the macros: callers pass an ordinary Clojure
;; vector for every Vector2/Vector3 argument and never touch a raw pointer.

(defn with-v3-point
  "Call `f` with an initialised Vector3 pointer for `point`."
  [point f]
  (ffi/with-layout [p rl/vector3-layout]
    (apply write-v3! p point)
    (f p)))

(defn with-v2-point
  "Call `f` with an initialised Vector2 pointer for `point`."
  [point f]
  (ffi/with-layout [p rl/vector2-layout]
    (apply write-v2! p point)
    (f p)))

(defn draw-poly-lines!
  "Outline a regular polygon centred at [cx cy]."
  [cx cy sides radius rotation color]
  (with-v2 [center [cx cy]]
    (rl/draw-poly-lines center (int sides) (float radius) (float rotation) color)))

(defn- float-points
  "Flatten [[x y] ...] into the interleaved float array raylib expects."
  [points]
  (let [n (count points)
        arr (float-array (* 2 n))]
    (dotimes [i n]
      (let [[x y] (nth points i)]
        (aset-float arr (* 2 i) (float x))
        (aset-float arr (inc (* 2 i)) (float y))))
    arr))

(defn draw-spline!
  "Draw a spline through `points`. `kind` is :linear, :basis, :catmull-rom,
   :bezier-quadratic or :bezier-cubic. The point buffer lives in a confined
   arena for exactly one C call."
  [kind points thick color]
  (when (>= (count points) 2)
    (with-open [arena (ffi/confined-arena)]
      (let [arr (float-points points)
            p (ffi/alloc arena (alength arr))]
        (ffi/write-array p :float arr)
        (case kind
          :linear           (rl/draw-spline-linear p (count points) (float thick) color)
          :basis            (rl/draw-spline-basis p (count points) (float thick) color)
          :bezier-quadratic (rl/draw-spline-bezier-quadratic p (count points) (float thick) color)
          :bezier-cubic     (rl/draw-spline-bezier-cubic p (count points) (float thick) color)
          (rl/draw-spline-catmull-rom p (count points) (float thick) color))))))

(defn draw-gradient-rect!
  "Rectangle with a four-corner colour gradient."
  [x y w h c1 c2 c3 c4]
  (with-rect [rec [x y w h]]
    (rl/draw-rectangle-gradient-ex rec c1 c2 c3 c4)))

;; --- 3D primitives from plain vectors --------------------------------------

(defn draw-cube!
  [center w h d color]
  (with-v3-point center (fn [p] (rl/draw-cube p w h d color))))

(defn draw-cube-wires!
  [center w h d color]
  (with-v3-point center (fn [p] (rl/draw-cube-wires p w h d color))))

(defn draw-sphere!
  [center radius color]
  (with-v3-point center (fn [p] (rl/draw-sphere p (float radius) color))))

(defn draw-sphere-ex!
  [center radius rings slices color]
  (with-v3-point center
                 (fn [p] (rl/draw-sphere-ex p (float radius)
                                            (int rings) (int slices) color))))

(defn draw-cylinder!
  [center radius-top radius-bottom height slices color]
  (with-v3-point center
                 (fn [p] (rl/draw-cylinder p (float radius-top) (float radius-bottom)
                                           (float height) (int slices) color))))

(defn draw-capsule!
  [start end radius rings slices color]
  (with-v3-point start
                 (fn [a]
                   (with-v3-point end
                                  (fn [b]
                                    (rl/draw-capsule a b (float radius)
                                                     (int rings) (int slices) color))))))

(defn draw-plane!
  [center size color]
  (with-v3-point center
                 (fn [p]
                   (with-v2-point size (fn [s] (rl/draw-plane p s color))))))

(defn draw-line-3d!
  [start end color]
  (with-v3-point start
                 (fn [a]
                   (with-v3-point end (fn [b] (rl/draw-line-3d a b color))))))

(defn draw-billboard!
  [camera texture center size color]
  (with-texture [t2d texture]
    (with-v3-point center
                   (fn [c] (rl/draw-billboard camera t2d c (float size) color)))))
