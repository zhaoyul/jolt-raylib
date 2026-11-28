(ns l19-shaders
  "Lesson 19: shader showcase.

     jolt -m l19-shaders
     (require 'l19-shaders) (l19-shaders/start!) (l19-shaders/stop!)

   Nine fragment shaders from the upstream shaders examples: custom uniforms,
   grayscale, palette switching, texture waves, Julia/Mandelbrot sets,
   vignette, rounded rectangles and CRT scanlines. Shaders are compiled from
   strings in :setup, uniforms are set through typed pointers, and :teardown
   unloads every program. Edit a GLSL string in lesson.shader, reload that
   file, and the running window picks up the change on the next frame."
  (:require [lesson.draw :as draw]
            [lesson.gfx :as gfx]
            [lesson.math :as m]
            [lesson.runtime :as rt]
            [lesson.shader :as shader]
            [lesson.showcase :as showcase]
            [lesson.texture :as texture]
            [raylib.ffi :as rl]))

(defonce resources (atom nil))

(def kinds
  [:plain :grayscale :palette :waves :julia :mandelbrot
   :vignette :rounded :scanlines])

(defn- compile-safe
  [kind]
  (try
    (shader/load! kind)
    (catch Throwable t
      (println "shader" kind "failed:" (.getMessage t))
      nil)))

(defn setup!
  []
  (let [shaders (into {} (map (fn [k] [k (compile-safe k)]) kinds))
        checker (texture/load-rgba! (texture/checker-bytes 256 256 32 rl/ORANGE rl/PURPLE)
                                    256 256)]
    (reset! resources {:shaders shaders :checker checker})
    @resources))

(defn teardown!
  [_]
  (when-let [{:keys [shaders checker]} @resources]
    (doseq [[_ s] shaders] (when s (shader/unload! s)))
    (texture/unload! checker))
  (reset! resources nil)
  :released)

(defn- shader-resource
  [kind]
  (get-in @resources [:shaders kind]))

(defn- draw-fullscreen-texture!
  [texture-resource]
  (when texture-resource
    (texture/draw-pro! texture-resource 0 0 (:width texture-resource)
                       (:height texture-resource) 0 0 800 450 0.0)))

(defn- with-shader-scene!
  [kind f]
  (shader/begin! (shader-resource kind)
                 (fn [] (f (shader-resource kind))))
  ;; HUD stays unshaded: text must remain readable even on a broken GPU.
  (rl/draw-text (str "shader: " (name kind)
                     "   valid="(shader/valid? (shader-resource kind)))
                20 45 18 rl/WHITE))

(defn draw-custom-uniform!
  [{:keys [t]}]
  (with-shader-scene!
    :palette
    (fn [res]
      (shader/set-float! res "time" t)
      (shader/set-int-as-float! res "palette" 0)
      (draw-fullscreen-texture! (:checker @resources))))
  (rl/draw-text "uniform float time drives the palette" 20 75 20 rl/YELLOW))

(defn draw-grayscale!
  [_]
  (with-shader-scene!
    :grayscale
    (fn [_]
      (draw/draw-gradient-rect! 60 120 680 260
                                rl/RED rl/GREEN rl/BLUE rl/YELLOW)))
  (rl/draw-text "dot(rgb, luminance) turns the gradient grey" 20 75 20 rl/YELLOW))

(defn update-palette
  [state _]
  (let [p (:params state)
        palette (cond (rl/is-key-pressed rl/KEY-Q) (mod (dec (:palette p)) 3)
                      (rl/is-key-pressed rl/KEY-E) (mod (inc (:palette p)) 3)
                      :else (:palette p))]
    (assoc state :params (assoc p :palette palette))))

(defn draw-palette!
  [{:keys [t params]}]
  (with-shader-scene!
    :palette
    (fn [res]
      (shader/set-float! res "time" t)
      (shader/set-int-as-float! res "palette" (:palette params))
      (draw-fullscreen-texture! (:checker @resources))))
  (rl/draw-text (str "Q/E palette " (:palette params) "   uniforms: time, palette")
                20 75 20 rl/YELLOW))

(defn update-amplitude
  [state _]
  (let [p (:params state)
        amplitude (cond (rl/is-key-pressed rl/KEY-Q) (- (:amplitude p) 0.01)
                        (rl/is-key-pressed rl/KEY-E) (+ (:amplitude p) 0.01)
                        :else (:amplitude p))]
    (assoc state :params (assoc p :amplitude (m/clamp amplitude 0.0 0.12)))))

(defn draw-waves!
  [{:keys [t params]}]
  (with-shader-scene!
    :waves
    (fn [res]
      (shader/set-float! res "time" t)
      (shader/set-float! res "amplitude" (:amplitude params))
      (draw-fullscreen-texture! (:checker @resources))))
  (rl/draw-text (str "Q/E amplitude " (float (:amplitude params)))
                20 75 20 rl/YELLOW))

(defn draw-julia!
  [{:keys [t]}]
  (let [[mx my] (gfx/mouse-pos)
        cx (m/clamp (/ (- mx 400.0) 400.0) -1.0 1.0)
        cy (m/clamp (/ (- my 225.0) 225.0) -1.0 1.0)]
    (with-shader-scene!
      :julia
      (fn [res]
        (shader/set-vec2! res "resolution" 800.0 450.0)
        (shader/set-float! res "time" t)
        (shader/set-vec2! res "c" (- 0.7885 (* 0.2 cx)) (* 0.2 cy))
        (rl/draw-rectangle 0 0 800 450 rl/WHITE)))
    (rl/draw-text (str "mouse moves the complex constant c = ("
                       (float (- 0.7885 (* 0.2 cx))) ", "
                       (float (* 0.2 cy)) ")")
                  20 75 20 rl/YELLOW)))

(defn update-zoom
  [state _]
  (let [p (:params state)
        zoom (cond (rl/is-key-pressed rl/KEY-Q) (* (:zoom p) 0.8)
                   (rl/is-key-pressed rl/KEY-E) (* (:zoom p) 1.25)
                   :else (:zoom p))]
    (assoc state :params (assoc p :zoom (m/clamp zoom 0.004 4.0)))))

(defn draw-mandelbrot!
  [{:keys [params]}]
  (with-shader-scene!
    :mandelbrot
    (fn [res]
      (shader/set-vec2! res "resolution" 800.0 450.0)
      (shader/set-float! res "zoom" (:zoom params))
      (rl/draw-rectangle 0 0 800 450 rl/WHITE)))
  (rl/draw-text (str "Q/E zoom " (float (:zoom params))) 20 75 20 rl/YELLOW))

(defn update-amount
  [state _]
  (let [p (:params state)
        amount (cond (rl/is-key-pressed rl/KEY-Q) (- (:amount p) 0.5)
                     (rl/is-key-pressed rl/KEY-E) (+ (:amount p) 0.5)
                     :else (:amount p))]
    (assoc state :params (assoc p :amount (m/clamp amount 0.0 6.0)))))

(defn draw-vignette!
  [{:keys [params]}]
  (with-shader-scene!
    :vignette
    (fn [res]
      (shader/set-float! res "amount" (:amount params))
      (draw-fullscreen-texture! (:checker @resources))))
  (rl/draw-text (str "Q/E amount " (float (:amount params))) 20 75 20 rl/YELLOW))

(defn update-radius
  [state _]
  (let [p (:params state)
        radius (cond (rl/is-key-pressed rl/KEY-Q) (- (:radius p) 0.05)
                     (rl/is-key-pressed rl/KEY-E) (+ (:radius p) 0.05)
                     :else (:radius p))]
    (assoc state :params (assoc p :radius (m/clamp radius 0.05 0.5)))))

(defn draw-rounded!
  [{:keys [params]}]
  (with-shader-scene!
    :rounded
    (fn [res]
      (shader/set-float! res "radius" (:radius params))
      (draw-fullscreen-texture! (:checker @resources))))
  (rl/draw-text (str "Q/E corner radius " (float (:radius params)))
                20 75 20 rl/YELLOW))

(defn draw-scanlines!
  [{:keys [t]}]
  (with-shader-scene!
    :scanlines
    (fn [res]
      (shader/set-vec2! res "resolution" 800.0 450.0)
      (shader/set-float! res "time" t)
      (draw-fullscreen-texture! (:checker @resources))))
  (rl/draw-text "CRT-style scanlines and flicker from gl_FragCoord" 20 75 20 rl/YELLOW))

(def scenes
  [{:name "custom uniform" :source "shaders/shaders_custom_uniform"
    :params {} :draw draw-custom-uniform!}
   {:name "grayscale" :source "shaders/shaders_postprocessing"
    :params {} :draw draw-grayscale!}
   {:name "palette" :source "shaders/shaders_palette_switch"
    :params {:palette 0} :update update-palette :draw draw-palette!}
   {:name "waves" :source "shaders/shaders_texture_waves"
    :params {:amplitude 0.04} :update update-amplitude :draw draw-waves!}
   {:name "julia set" :source "shaders/shaders_julia_set"
    :params {} :draw draw-julia!}
   {:name "mandelbrot" :source "shaders/shaders_mandelbrot_set"
    :params {:zoom 0.02} :update update-zoom :draw draw-mandelbrot!}
   {:name "vignette" :source "shaders/shaders_simple_mask"
    :params {:amount 2.0} :update update-amount :draw draw-vignette!}
   {:name "rounded mask" :source "shaders/shaders_rounded_rectangle"
    :params {:radius 0.25} :update update-radius :draw draw-rounded!}
   {:name "scanlines" :source "shaders/shaders_texture_tiling"
    :params {} :draw draw-scanlines!}])

(showcase/defshowcase :l19
  {:title "Jolt + raylib - L19 shader showcase"
   :background rl/DARKGRAY
   :setup setup!
   :teardown teardown!
   :footer "1-9: scene   [ ]: cycle   Q/E: uniform   P: pause (uniforms freeze)"})

(comment
  (start!)
  (stop!)
  (rt/pause!)
  (showcase/params! assoc :palette 2)
  (rt/resume!))
