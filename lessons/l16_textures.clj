(ns l16-textures
  "Lesson 16: images and textures showcase.

     jolt -m l16-textures
     (require 'l16-textures) (l16-textures/start!) (l16-textures/stop!)

   Gallery of Image / Texture2D. Featured scene: filters/wrap (`5`) —
   LoadTexture of assets/l16-checker.png (run from the project root).
   Sprite sheet (`4`) is still the generated L05 creature.

   Homework: add a `:fps` param to the sprite scene and change it from
   the REPL; default the filter scene to TEXTURE-FILTER-POINT."
  (:require [jolt.ffi :as ffi]
            [l05-sprites :as sprites]
            [lesson.gfx :as gfx]
            [lesson.math :as m]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            [lesson.texture :as texture]
            [raylib.ffi :as rl]))

(defonce resources (atom nil))

(defn- gen!
  [f]
  (texture/image->texture! f))

(defn- make-resources!
  []
  {:generated
   {:color (gen! (fn [img] (rl/gen-image-color img 160 100 rl/SKYBLUE)))
    :gradient (gen! (fn [img] (rl/gen-image-gradient-linear img 160 100 0
                                                           rl/ORANGE rl/MAGENTA)))
    :checked (gen! (fn [img] (rl/gen-image-checked img 160 100 8 5
                                                  rl/DARKGRAY rl/YELLOW)))
    :noise (gen! (fn [img] (rl/gen-image-white-noise img 160 100 (float 0.35))))
    :cellular (gen! (fn [img] (rl/gen-image-cellular img 160 100 16)))}

   :processed
   {:original (gen! (fn [img] (rl/gen-image-gradient-radial img 160 100
                                                           (float 0.5)
                                                           rl/YELLOW rl/BLUE)))
    :flipped (gen! (fn [img]
                     (rl/gen-image-gradient-linear img 160 100 0 rl/GREEN rl/BLUE)
                     (rl/image-flip-horizontal img)))
    :tinted (gen! (fn [img]
                    (rl/gen-image-gradient-linear img 160 100 0 rl/WHITE rl/GRAY)
                    (rl/image-color-tint img rl/MAGENTA)))
    :gray (gen! (fn [img]
                  (rl/gen-image-white-noise img 160 100 (float 0.5))
                  (rl/image-color-grayscale img)))
    :inverted (gen! (fn [img]
                      (rl/gen-image-checked img 160 100 4 4 rl/WHITE rl/BLACK)
                      (rl/image-color-invert img)))}

   :painted
   (gen! (fn [img]
           (rl/gen-image-color img 320 180 rl/RAYWHITE)
           (rl/image-draw-rectangle img 20 20 130 140 rl/SKYBLUE)
           (rl/image-draw-circle img 235 70 48 rl/ORANGE)
           (rl/image-draw-line img 180 160 300 40 4 rl/RED)
           (rl/image-draw-text img "ImageDrawText" 165 135 16 rl/DARKGRAY)))

   :checker
   (let [tex (texture/load-file! "assets/l16-checker.png")]
     (if (pos? (int (:id tex 0)))
       (do (texture/set-filter! tex rl/TEXTURE-FILTER-LINEAR)
           (texture/set-wrap! tex rl/TEXTURE-WRAP-REPEAT)
           tex)
       (texture/load-rgba! (texture/checker-bytes 256 256 32 rl/BLUE rl/YELLOW)
                           256 256
                           :filter rl/TEXTURE-FILTER-LINEAR
                           :wrap rl/TEXTURE-WRAP-REPEAT)))

   :stripes
   (texture/load-rgba! (texture/stripe-bytes 256 180 32 rl/SKYBLUE rl/WHITE)
                       256 180
                       :wrap rl/TEXTURE-WRAP-REPEAT)

   :noise
   (texture/load-rgba! (texture/noise-bytes 256 256 48) 256 256)

   :sprite
   (texture/load-rgba! (sprites/sprite-bytes) sprites/sheet-width sprites/sheet-height
                       :filter rl/TEXTURE-FILTER-POINT)

   :screen
   (let [p (ffi/alloc rl/render-texture-layout)]
     (rl/load-render-texture p 320 180)
     p)})

(defn setup!
  []
  (let [r (make-resources!)]
    (reset! resources r)
    r))

(defn- unload-map
  [m]
  (doseq [[_ t] m] (texture/unload! t)))

(defn teardown!
  [_]
  (let [{:keys [generated processed painted checker stripes noise sprite screen]}
        @resources]
    (unload-map generated)
    (unload-map processed)
    (doseq [t [painted checker stripes noise sprite]] (texture/unload! t))
    (when-let [p screen]
      (try (rl/unload-render-texture p) (catch Throwable _ nil))
      (try (ffi/free p) (catch Throwable _ nil)))
    (reset! resources nil))
  :released)

(defn- draw-texture-grid!
  [title textures]
  (rl/draw-text title 20 50 20 rl/WHITE)
  (doseq [[i [label t]] (map-indexed vector textures)]
    (let [x (+ 30 (* i 155))]
      (texture/draw-at! t x 110)
      (rl/draw-rectangle-lines x 110 160 100 rl/LIGHTGRAY)
      (rl/draw-text label x 220 14 rl/YELLOW))))

(defn draw-generation!
  [_]
  (draw-texture-grid! "GenImageColor / Gradient / Checked / WhiteNoise / Cellular"
                      (:generated @resources)))

(defn draw-processing!
  [_]
  (draw-texture-grid! "ImageFlipHorizontal / Tint / Grayscale / Invert"
                      (:processed @resources)))

(defn draw-image-drawing!
  [_]
  (rl/draw-text "ImageDrawRectangle / Circle / Line / Text -> rlLoadTexture"
                20 50 18 rl/DARKGRAY)
  (when-let [t (:painted @resources)]
    (texture/draw-at! t 240 130))
  (rl/draw-text "CPU pixels can be edited before they ever reach VRAM"
                100 350 18 rl/BLUE))

(defn draw-sprite!
  [{:keys [t]}]
  (when-let [sheet (:sprite @resources)]
    (let [frame (mod (int (* t 8.0)) 4)
          scale 5.0]
      (rl/draw-text "one texture, four source rectangles" 20 50 20 rl/DARKGRAY)
      (texture/draw-pro! sheet (* frame sprites/frame-size) 0
                         sprites/frame-size sprites/frame-size
                         320 160 (* sprites/frame-size scale)
                         (* sprites/frame-size scale) 0.0)
      (rl/draw-text (str "frame " frame) 20 100 24 rl/RED))))

(defn update-filter
  [state _]
  (let [p (:params state)
        filter (cond (rl/is-key-pressed rl/KEY-Q) rl/TEXTURE-FILTER-POINT
                     (rl/is-key-pressed rl/KEY-W) rl/TEXTURE-FILTER-LINEAR
                     :else (:filter p))
        wrap (cond (rl/is-key-pressed rl/KEY-E) rl/TEXTURE-WRAP-CLAMP
                   (rl/is-key-pressed rl/KEY-T) rl/TEXTURE-WRAP-REPEAT
                   :else (:wrap p))]
    (when-let [t (:checker @resources)]
      (texture/set-filter! t filter)
      (texture/set-wrap! t wrap))
    (assoc state :params {:filter filter :wrap wrap})))

(defn draw-filter!
  [{:keys [params]}]
  (rl/draw-text "LoadTexture assets/l16-checker.png   Q/W filter   E/T wrap"
                20 50 18 rl/DARKGRAY)
  (rl/draw-text (str "filter=" (if (= rl/TEXTURE-FILTER-POINT (:filter params))
                                 "POINT" "LINEAR")
                     "  wrap=" (if (= rl/TEXTURE-WRAP-CLAMP (:wrap params))
                                 "CLAMP" "REPEAT")
                     "  id=" (get-in @resources [:checker :id]))
                20 85 20 rl/RED)
  (when-let [t (:checker @resources)]
    (texture/draw-pro! t 0 0 (:width t) (:height t) 100 140 600 300 0.0)))

(defn update-blend
  [state _]
  (let [p (:params state)
        mode (cond (rl/is-key-pressed rl/KEY-Q) rl/BLEND-ALPHA
                   (rl/is-key-pressed rl/KEY-W) rl/BLEND-ADDITIVE
                   (rl/is-key-pressed rl/KEY-E) rl/BLEND-MULTIPLIED
                   :else (:mode p))]
    (assoc state :params (assoc p :mode mode))))

(defn draw-texture-blend!
  [{:keys [t params]}]
  (let [names {rl/BLEND-ALPHA "ALPHA" rl/BLEND-ADDITIVE "ADDITIVE"
               rl/BLEND-MULTIPLIED "MULTIPLIED"}]
    (rl/draw-text "Q/W/E: blend textured particles" 20 50 18 rl/DARKGRAY)
    (rl/draw-text (str "mode " (get names (:mode params) "?")) 20 80 22 rl/RED)
    (rl/begin-blend-mode (:mode params))
    (try
      (dotimes [i 28]
        (let [x (+ 180 (* 17 i))
              y (+ 260 (* 100 (Math/sin (+ t (* i 0.37)))))
              tint (m/with-alpha (m/rainbow i 18.0) 0.45)]
          (texture/draw-pro! (:checker @resources) 0 0 32 32
                             (- x 20) (- y 20) 40 40 (* i 7.0) tint)))
      (finally (rl/end-blend-mode)))))

(defn- screen-descriptor
  [p]
  {:id (ffi/read-field p rl/render-texture-layout [:texture :id])
   :width (ffi/read-field p rl/render-texture-layout [:texture :width])
   :height (ffi/read-field p rl/render-texture-layout [:texture :height])
   :mipmaps (ffi/read-field p rl/render-texture-layout [:texture :mipmaps])
   :format (ffi/read-field p rl/render-texture-layout [:texture :format])})

(defn draw-screen-buffer!
  [{:keys [t]}]
  (when-let [p (:screen @resources)]
    (rl/begin-texture-mode p)
    (try
      (rl/clear-background rl/BLACK)
      (dotimes [i 8]
        (rl/draw-circle (+ 40 (* i 40)) (+ 90 (* 20 (Math/sin (+ t i))))
                        18.0 (m/rainbow i 8.0)))
      (rl/draw-text "320x180 buffer" 20 150 18 rl/WHITE)
      (finally (rl/end-texture-mode)))
    (let [desc (screen-descriptor p)]
      (rl/draw-text "BeginTextureMode -> DrawTexturePro" 20 50 18 rl/DARKGRAY)
      (texture/draw-pro! desc 0 0 (:width desc) (- (:height desc))
                         80 110 640 300 0.0))))

(defn- parallax-offset
  "Pure: each layer scrolls at its own speed."
  [t speed width]
  (mod (* t speed) (double width)))

(defn draw-parallax!
  [{:keys [t]}]
  (rl/draw-text "background scrolling with repeated source rectangles"
                20 50 18 rl/DARKGRAY)
  (when-let [far (:stripes @resources)]
    (when-let [near (:noise @resources)]
      (let [shift-far (parallax-offset t 12.0 256.0)
            shift-near (parallax-offset t 48.0 256.0)]
        (dotimes [i 6]
          (texture/draw-rec! far 0 0 256 180
                             (- (* i 256) (int shift-far)) 100 rl/WHITE))
        (rl/draw-rectangle 0 250 800 160 (rl/rgba 0 0 0 80))
        (dotimes [i 6]
          (texture/draw-rec! near 0 0 256 256
                             (- (* i 256) (int shift-near)) 230 rl/WHITE))))))

(defn draw-srcrec-dstrec!
  [{:keys [t]}]
  (let [[mx my] (gfx/mouse-pos)
        sw 64.0 sh 64.0
        sx (m/clamp (- mx 32.0) 0.0 192.0)
        sy (m/clamp (- my 32.0) 0.0 192.0)]
    (rl/draw-text "DrawTexturePro: move the mouse to pick a source rectangle"
                  20 50 18 rl/DARKGRAY)
    (when-let [tex (:checker @resources)]
      (texture/draw-pro! tex sx sy sw sh 80 120 320 320 (* 20.0 (Math/sin t)))
      (texture/draw-pro! tex sx sy sw sh 480 160 240 240 (* -30.0 (Math/cos t))))
    (rl/draw-text (str "src (" (int sx) ", " (int sy) ")  "
                       "mouse (" (int mx) ", " (int my) ")")
                  20 400 18 rl/RED)))

(def scenes
  [{:name "image gen" :source "textures/textures_image_generation"
    :params {} :draw draw-generation!}
   {:name "image process" :source "textures/textures_image_processing"
    :params {} :draw draw-processing!}
   {:name "image draw" :source "textures/textures_image_drawing"
    :params {} :draw draw-image-drawing!}
   {:name "sprite sheet" :source "textures/textures_sprite_animation"
    :params {} :draw draw-sprite!}
   {:name "filters/wrap" :source "textures/textures_image_loading"
    :params {:filter rl/TEXTURE-FILTER-LINEAR :wrap rl/TEXTURE-WRAP-REPEAT}
    :update update-filter :draw draw-filter!}
   {:name "blend textures" :source "textures/textures_particles_blending"
    :params {:mode rl/BLEND-ADDITIVE} :update update-blend :draw draw-texture-blend!}
   {:name "screen buffer" :source "textures/textures_screen_buffer"
    :params {} :draw draw-screen-buffer!}
   {:name "parallax" :source "textures/textures_background_scrolling"
    :params {} :draw draw-parallax!}
   {:name "src/dst rect" :source "textures/textures_srcrec_dstrec"
    :params {} :draw draw-srcrec-dstrec!}])

(showcase/defshowcase :l16
  {:title "Jolt + raylib - L16 textures showcase"
   :background rl/RAYWHITE
   :setup setup!
   :teardown teardown!
   :footer "1-9: scene   [ ]: cycle   Q/W/E/T: tune"})

(comment
  (start!)
  (stop!)
  (rt/pause!)
  (showcase/select! 3)
  (rt/resume!))
