(ns lesson.texture
  "Procedural images and textures for the showcase lessons.

   L05 taught the raw recipe once: rlLoadTexture copies RGBA bytes into VRAM
   and a hand-written Texture2D descriptor is passed by value to DrawTexture*.
   This namespace packages that recipe so the texture showcase can concentrate
   on *what* each image generation/processing function does. Every texture is
   stored as a plain map {:id w h mipmaps format}; `:setup` / `:teardown` own
   the GPU lifetime."
  (:require [jolt.ffi :as ffi]
            [lesson.draw :as draw]
            [lesson.math :as m]
            [raylib.ffi :as rl]))

(defn set-filter!
  [texture filter]
  (draw/with-texture [tex texture]
    (rl/set-texture-filter tex (int filter)))
  texture)

(defn set-wrap!
  [texture wrap]
  (draw/with-texture [tex texture]
    (rl/set-texture-wrap tex (int wrap)))
  texture)

(defn load-rgba!
  "Upload an RGBA byte array. `filter` / `wrap` are raylib enum ints."
  [bytes width height & {:keys [filter wrap mipmaps]
                         :or {mipmaps 1}}]
  (with-open [arena (ffi/confined-arena)]
    (let [p (ffi/alloc arena (alength bytes))]
      (ffi/write-array p bytes)
      (let [texture {:id (rl/rl-load-texture p (int width) (int height)
                                             rl/PIXELFORMAT-R8G8B8A8 (int mipmaps))
                     :width width :height height :mipmaps mipmaps
                     :format rl/PIXELFORMAT-R8G8B8A8}]
        (when filter (set-filter! texture filter))
        (when wrap (set-wrap! texture wrap))
        texture))))

(defn load-file!
  "LoadTexture from a relative path. cwd is the project root when you
   `jolt -m` / start the nREPL there. Returns the same map as `load-rgba!`;
   `:id` is 0 if the file was missing."
  [path]
  (ffi/with-layout [tex rl/texture-layout]
    (rl/load-texture path tex)
    {:id (ffi/read-field tex rl/texture-layout :id)
     :width (ffi/read-field tex rl/texture-layout :width)
     :height (ffi/read-field tex rl/texture-layout :height)
     :mipmaps (ffi/read-field tex rl/texture-layout :mipmaps)
     :format (ffi/read-field tex rl/texture-layout :format)}))

(defn image->texture!
  "Call `make-image` with a fresh Image* storage pointer, upload the result and
   unload the CPU-side image. The returned map owns only the GPU texture."
  [make-image]
  (let [img (ffi/alloc rl/image-layout)]
    (try
      (make-image img)
      (let [width (ffi/read-field img rl/image-layout :width)
            height (ffi/read-field img rl/image-layout :height)
            mipmaps (ffi/read-field img rl/image-layout :mipmaps)
            format (ffi/read-field img rl/image-layout :format)
            data (ffi/read-field img rl/image-layout :data)
            texture {:id (rl/rl-load-texture data (int width) (int height)
                                             (int format) (int mipmaps))
                     :width width :height height :mipmaps mipmaps :format format}]
        ;; rlLoadTexture copied the pixels; the Image buffer is ours to release.
        (rl/unload-image img)
        texture)
      (finally
        (ffi/free img)))))

(defn unload!
  [texture]
  (when-let [{:keys [id]} texture]
    (try (rl/rl-unload-texture (int id)) (catch Throwable _ nil)))
  nil)

(defn draw-at!
  [texture x y & [tint]]
  (draw/with-texture [tex texture]
    (rl/draw-texture tex (int x) (int y) (or tint rl/WHITE))))

(defn draw-rec!
  "Draw one source rectangle of a texture at [dx dy]."
  [texture sx sy sw sh dx dy & [tint]]
  (draw/with-texture [tex texture]
    (draw/with-rect [src [sx sy sw sh]]
      (draw/with-v2 [pos [dx dy]]
        (rl/draw-texture-rec tex src pos (or tint rl/WHITE))))))

(defn draw-pro!
  "Scaled, rotated DrawTexturePro from plain numbers."
  [texture sx sy sw sh dx dy dw dh rotation & [tint]]
  (draw/with-texture [tex texture]
    (draw/with-rect [src [sx sy sw sh]]
      (draw/with-rect [dst [dx dy dw dh]]
        (draw/with-v2 [origin [0.0 0.0]]
          (rl/draw-texture-pro tex src dst origin
                               (float (or rotation 0.0)) (or tint rl/WHITE)))))))

(defn checker-bytes
  "Pure RGBA checkerboard, useful for demonstrating filters and tiling."
  [width height size color-a color-b]
  (let [[r1 g1 b1 a1] (m/unpack color-a)
        [r2 g2 b2 a2] (m/unpack color-b)
        bs (byte-array (* width height 4))]
    (dotimes [y height]
      (dotimes [x width]
        (let [[r g b a] (if (= 0 (mod (+ (quot x size) (quot y size)) 2))
                          [r1 g1 b1 a1] [r2 g2 b2 a2])
              i (* 4 (+ (* y width) x))]
          (aset-byte bs i (unchecked-byte r))
          (aset-byte bs (inc i) (unchecked-byte g))
          (aset-byte bs (+ i 2) (unchecked-byte b))
          (aset-byte bs (+ i 3) (unchecked-byte a)))))
    bs))

(defn stripe-bytes
  "Pure RGBA vertical stripes; `period` counts pixels per pair."
  [width height period color-a color-b]
  (let [[r1 g1 b1 a1] (m/unpack color-a)
        [r2 g2 b2 a2] (m/unpack color-b)
        bs (byte-array (* width height 4))]
    (dotimes [y height]
      (dotimes [x width]
        (let [[r g b a] (if (zero? (mod (quot x period) 2))
                          [r1 g1 b1 a1] [r2 g2 b2 a2])
              i (* 4 (+ (* y width) x))]
          (aset-byte bs i (unchecked-byte r))
          (aset-byte bs (inc i) (unchecked-byte g))
          (aset-byte bs (+ i 2) (unchecked-byte b))
          (aset-byte bs (+ i 3) (unchecked-byte a)))))
    bs))

(defn noise-bytes
  "Pure deterministic value-noise field in colour."
  [width height scale]
  (let [bs (byte-array (* width height 4))]
    (dotimes [y height]
      (dotimes [x width]
        (let [v (int (* 255.0 (m/value-noise x y scale)))
              i (* 4 (+ (* y width) x))]
          (aset-byte bs i (unchecked-byte v))
          (aset-byte bs (inc i) (unchecked-byte v))
          (aset-byte bs (+ i 2) (unchecked-byte v))
          (aset-byte bs (+ i 3) (unchecked-byte 255)))))
    bs))
