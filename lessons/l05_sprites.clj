(ns l05-sprites
  "Lesson 5: a procedurally generated sprite sheet and frame animation.

    jolt -m l05-sprites

    (require 'l05-sprites)
    (l05-sprites/start!)     ; future returns immediately
    (l05-sprites/stop!)

  LEFT/RIGHT walk the little creature. Its 4 frames live in one 128x32 RGBA
  texture built in memory, no image file. The runtime's :setup / :teardown
  hooks own the GPU texture, so stop! always releases it.

  Homework: recolor `pixel-rgba`; mirror the sprite when walking left;
  inspect `(take 16 (sprite-bytes))`. Reload needs stop!/start! because
  the texture is uploaded in `:setup`."
  (:require [jolt.ffi :as ffi]
            [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def window-width 800)
(def frame-size 32)
(def frame-count 4)
(def sheet-width (* frame-count frame-size))
(def sheet-height frame-size)
(def move-speed 220.0)

;; [center-y radius-y] per frame: squash and stretch for a walk cycle.
(def shapes [[17 9] [19 7] [17 9] [15 11]])

(def initial-state
  {:x 370.0 :y 195.0 :frame 0 :anim 0.0})

(defn clamp
  [v lo hi]
  (max lo (min hi v)))

(defn pixel-rgba
  "Pure RGBA for one pixel of frame f, or nil where the sprite is transparent."
  [f x y]
  (let [[cy ry] (nth shapes f)
        nx (/ (- x 16.0) 11.0)
        ny (/ (- y (float cy)) (float ry))
        inside? (<= (+ (* nx nx) (* ny ny)) 1.0)
        eye-left? (and (<= 12 x 13) (<= 13 y 15))
        eye-right? (and (<= 19 x 20) (<= 13 y 15))]
    (cond
      (or eye-left? eye-right?) [255 255 255 255]
      inside? [0 190 110 255]
      :else nil)))

(defn sprite-bytes
  "The whole 128x32 RGBA sheet as a byte-array. Pure, so the REPL can inspect it."
  []
  (let [bs (byte-array (* sheet-width sheet-height 4))]
    (dotimes [f frame-count]
      (dotimes [y sheet-height]
        (dotimes [x frame-size]
          (when-let [[r g b a] (pixel-rgba f x y)]
            (let [i (* 4 (+ (* y sheet-width) (* f frame-size) x))]
              (aset-byte bs i (unchecked-byte r))
              (aset-byte bs (inc i) (unchecked-byte g))
              (aset-byte bs (+ i 2) (unchecked-byte b))
              (aset-byte bs (+ i 3) (unchecked-byte a)))))))
    bs))

(defonce texture (atom nil))

(defn setup!
  "Upload the generated pixels to VRAM. The arena frees the staging buffer
   before we return; rlLoadTexture has already copied the bytes."
  []
  (let [bytes (sprite-bytes)
        id (with-open [arena (ffi/confined-arena)]
             (let [p (ffi/alloc arena (alength bytes))]
               (ffi/write-array p bytes)
               (rl/rl-load-texture p sheet-width sheet-height
                                   rl/PIXELFORMAT-R8G8B8A8 1)))]
    (reset! texture {:id id :width sheet-width :height sheet-height})
    @texture))

(defn teardown!
  "Called by the runtime before the window closes."
  [_]
  (when-let [{:keys [id]} @texture]
    (rl/rl-unload-texture id))
  (reset! texture nil)
  :released)

(defn update-state!
  [s dt]
  (if (rl/is-key-pressed rl/KEY-R)
    initial-state
    (let [dir (cond (or (rl/is-key-down rl/KEY-LEFT) (rl/is-key-down rl/KEY-A)) -1
                    (or (rl/is-key-down rl/KEY-RIGHT) (rl/is-key-down rl/KEY-D)) 1
                    :else 0)
          x (clamp (+ (:x s) (* move-speed dir dt))
                   0.0 (- window-width frame-size))
          anim (+ (:anim s) (* dt (if (zero? dir) 0.0 8.0)))]
      (assoc s :x x :anim anim :frame (mod (int anim) frame-count)))))

(defn draw-sprite!
  "Build the three structs the call needs: Texture2D, source Rectangle, Vector2."
  [{:keys [x frame]} {:keys [id width height]}]
  (ffi/with-layout [tex rl/texture-layout]
    (ffi/write-field tex rl/texture-layout :id id)
    (ffi/write-field tex rl/texture-layout :width width)
    (ffi/write-field tex rl/texture-layout :height height)
    (ffi/write-field tex rl/texture-layout :mipmaps 1)
    (ffi/write-field tex rl/texture-layout :format rl/PIXELFORMAT-R8G8B8A8)
    (ffi/with-layout [src rl/rectangle-layout]
      (ffi/write-field src rl/rectangle-layout :x (float (* frame frame-size)))
      (ffi/write-field src rl/rectangle-layout :y (float 0.0))
      (ffi/write-field src rl/rectangle-layout :width (float frame-size))
      (ffi/write-field src rl/rectangle-layout :height (float frame-size))
      (ffi/with-layout [pos rl/vector2-layout]
        (ffi/write-field pos rl/vector2-layout :x (float x))
        (ffi/write-field pos rl/vector2-layout :y (float 195.0))
        (rl/draw-texture-rec tex src pos rl/WHITE)))))

(defn draw!
  [s]
  (rl/draw-rectangle 0 400 window-width 50 rl/SKYBLUE)
  (when-let [t @texture]
    (draw-sprite! s t))
  (rl/draw-text (str "frame: " (:frame s) "   x: " (int (:x s)))
                20 20 20 rl/DARKGRAY))

(runtime/deflesson :l05
  {:title "Jolt + raylib - lesson 5"
   :initial-state initial-state
   :update update-state!
   :draw draw!
   :footer "LEFT/RIGHT: walk   R: reset"
   :setup setup!
   :teardown teardown!})

(comment
  (start!)
  (stop!)
  )
