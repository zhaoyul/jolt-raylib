(ns l14-core
  "Lesson 14: rcore internals showcase.

     jolt -m l14-core
     (require 'l14-core) (l14-core/start!) (l14-core/stop!)

   Where L13 looked at input, this lab looks at the frame itself: delta time,
   target FPS, render-to-texture, blend modes, the shared letterbox, Camera2D,
   key events, window flags and screenshots. The render texture is created in
   the spec's :setup hook and released in :teardown, so stop! / ESC are safe."
  (:require [jolt.ffi :as ffi]
            [lesson.draw :as draw]
            [lesson.gfx :as gfx]
            [lesson.math :as m]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            [lesson.viewport :as viewport]
            [raylib.ffi :as rl]))

(defn- clamp01 [x] (m/clamp x 0.0 1.0))

(defn- step-runner
  "Pure: move the runner with wrap-around, using dt."
  [{:keys [x vx]} dt]
  (let [nx (+ x (* vx (double dt)))
        [nx vx] (if (> nx 820.0) [-20.0 vx] [nx vx])]
    {:x nx :vx vx}))

(defn update-time
  [state dt]
  (assoc state :params (step-runner (:params state) dt)))

(defn draw-time!
  [{:keys [params t]}]
  (let [x (:x params)]
    (rl/draw-text "delta time drives motion, not frames" 20 50 20 rl/WHITE)
    (rl/draw-rectangle (int x) 190 60 60 rl/GREEN)
    (rl/draw-text (str "x=" (int x) "  t=" (float t) "s  dt=" (float (rl/get-frame-time)))
                  20 300 20 rl/YELLOW)
    (rl/draw-text "motion is identical at 30, 60 or 144 FPS" 20 340 16 rl/LIGHTGRAY)))

(defn- target-fps
  "Pure: Q slows down, E speeds up, clamped to a sane range."
  [fps delta]
  (m/clamp (+ fps delta) 10 144))

(defn update-fps
  [state _]
  (let [p (:params state)
        delta (cond (rl/is-key-pressed rl/KEY-Q) -10
                    (rl/is-key-pressed rl/KEY-E) 10
                    :else 0)
        fps (target-fps (:fps p) delta)]
    (when (not (zero? delta)) (rl/set-target-fps fps))
    (assoc state :params (assoc p :fps fps))))

(defn draw-fps!
  [{:keys [params]}]
  (rl/draw-text "SetTargetFPS: Q slower / E faster" 20 50 20 rl/WHITE)
  (rl/draw-text (str "target " (:fps params) "   actual " (rl/get-fps)) 20 100 28 rl/YELLOW)
  (dotimes [i 12]
    (rl/draw-rectangle (+ 30 (* i 60)) 300 40
                       (int (* 120.0 (clamp01 (/ (rl/get-fps) 120.0))))
                       (m/rainbow i 12.0))))

;; --- render texture ---------------------------------------------------------

(defonce mini-target (atom nil))

(defn setup-mini!
  []
  (let [p (ffi/alloc rl/render-texture-layout)]
    (rl/load-render-texture p 320 180)
    (reset! mini-target p)
    p))

(defn teardown-mini!
  [_]
  (when-let [p @mini-target]
    (try (rl/unload-render-texture p) (catch Throwable _ nil))
    (try (ffi/free p) (catch Throwable _ nil))
    (reset! mini-target nil))
  :released)

(defn- render-texture-descriptor
  [p]
  {:id (ffi/read-field p rl/render-texture-layout [:texture :id])
   :width (ffi/read-field p rl/render-texture-layout [:texture :width])
   :height (ffi/read-field p rl/render-texture-layout [:texture :height])
   :mipmaps (ffi/read-field p rl/render-texture-layout [:texture :mipmaps])
   :format (ffi/read-field p rl/render-texture-layout [:texture :format])})

(defn draw-render-texture!
  [{:keys [t]}]
  (when-let [p @mini-target]
    (rl/begin-texture-mode p)
    (try
      (rl/clear-background rl/SKYBLUE)
      (rl/draw-circle 90 90 52.0 rl/YELLOW)
      (rl/draw-rectangle 170 70 110 70 rl/MAGENTA)
      (rl/draw-text "virtual" 190 98 18 rl/WHITE)
      (finally (rl/end-texture-mode)))
    (let [desc (render-texture-descriptor p)]
      (rl/draw-text "Draw into a RenderTexture2D, then blit it" 20 50 20 rl/WHITE)
      (draw/with-texture [tex desc]
        (draw/with-rect [src [0 0 320 (- 180)]]
          (draw/with-rect [dst [80 130 640 360]]
            (draw/with-v2 [origin [0.0 0.0]]
              (rl/draw-texture-pro tex src dst origin (float 0.0) rl/WHITE)))))
      (rl/draw-text (str "texture " (:width desc) "x" (:height desc)
                         "  phase " (float t)) 80 510 16 rl/LIGHTGRAY))))

(defn- blend-name
  [id]
  (case id
    0 "ALPHA" 1 "ADDITIVE" 2 "MULTIPLIED" 4 "SUBTRACT" 5 "PREMULTIPLY"
    "UNKNOWN"))

(defn update-blend
  [state _]
  (let [p (:params state)
        mode (cond (rl/is-key-pressed rl/KEY-Q) rl/BLEND-ALPHA
                   (rl/is-key-pressed rl/KEY-W) rl/BLEND-ADDITIVE
                   (rl/is-key-pressed rl/KEY-E) rl/BLEND-MULTIPLIED
                   (rl/is-key-pressed rl/KEY-T) rl/BLEND-SUBTRACT-COLORS
                   :else (:mode p))]
    (assoc state :params (assoc p :mode mode))))

(defn draw-blend!
  [{:keys [t params]}]
  (rl/draw-text "Q/W/E/T: BeginBlendMode ALPHA/ADDITIVE/MULTIPLIED/SUBTRACT"
                20 50 16 rl/WHITE)
  (rl/draw-text (str "mode: " (blend-name (:mode params))) 20 78 24 rl/YELLOW)
  (rl/begin-blend-mode (:mode params))
  (try
    (dotimes [i 8]
      (let [x (+ 210 (* 55 i))
            y (+ 230 (* 70 (Math/sin (+ t (* i 0.5)))))]
        (rl/draw-circle x y 48.0 (m/with-alpha (m/rainbow i 8.0) 0.35))))
    (finally (rl/end-blend-mode)))
  (rl/draw-rectangle 20 350 760 60 (rl/rgba 255 255 255 220))
  (rl/draw-text "blend affects only the draws inside the mode" 35 368 20 rl/DARKGRAY))

(defn draw-letterbox!
  [_]
  (let [{:keys [scale offset-x offset-y]}
        (viewport/compute 800 450 (rl/get-screen-width) (rl/get-screen-height))
        [mx my] (gfx/mouse-pos)]
    (rl/draw-rectangle 0 0 800 (int offset-y) rl/GRAY)
    (rl/draw-rectangle 0 (- 450 (int offset-y)) 800 (int offset-y) rl/GRAY)
    (rl/draw-rectangle-lines 2 2 796 446 rl/YELLOW)
    (rl/draw-text (str "scale " (float scale) "  bars " (int offset-x) "/" (int offset-y))
                  20 50 20 rl/WHITE)
    (rl/draw-text "runtime renders 800x450, then letterboxes to the real window"
                  20 85 16 rl/LIGHTGRAY)
    (rl/draw-circle (int mx) (int my) 16.0 rl/RED)
    (rl/draw-text (str "mouse -> virtual (" (int mx) ", " (int my) ")")
                  20 130 18 rl/YELLOW)))

(defn- step-player
  "Pure: Camera2D target movement in world pixels."
  [{:keys [x y]} [dx dy]]
  [(m/clamp (+ x dx) 0.0 2400.0) (m/clamp (+ y dy) 0.0 1600.0)])

(defn update-camera2d
  [state _]
  (let [delta [(cond (or (rl/is-key-down rl/KEY-LEFT) (rl/is-key-down rl/KEY-A)) -8.0
                     (or (rl/is-key-down rl/KEY-RIGHT) (rl/is-key-down rl/KEY-D)) 8.0
                     :else 0.0)
               (cond (or (rl/is-key-down rl/KEY-UP) (rl/is-key-down rl/KEY-W)) -8.0
                     (or (rl/is-key-down rl/KEY-DOWN) (rl/is-key-down rl/KEY-S)) 8.0
                     :else 0.0)]
        [x y] (step-player (:params state) delta)]
    (assoc state :params {:x x :y y})))

(defn draw-camera2d!
  [{:keys [params t]}]
  (ffi/with-layout [cam rl/camera2d-layout]
    (ffi/write-field cam rl/camera2d-layout [:offset :x] (float 400.0))
    (ffi/write-field cam rl/camera2d-layout [:offset :y] (float 225.0))
    (ffi/write-field cam rl/camera2d-layout [:target :x] (float (:x params)))
    (ffi/write-field cam rl/camera2d-layout [:target :y] (float (:y params)))
    (ffi/write-field cam rl/camera2d-layout :rotation (float 0.0))
    (ffi/write-field cam rl/camera2d-layout :zoom (float 1.0))
    (rl/begin-mode-2d cam)
    (try
      (rl/draw-grid 2400 80.0 rl/DARKGRAY)
      (rl/draw-grid 2400 400.0 rl/GRAY)
      (rl/draw-rectangle (int (:x params)) (int (:y params)) 60 60 rl/GREEN)
      (dotimes [i 12]
        (rl/draw-circle (int (* i 190)) (int (+ 200 (* 90 (Math/sin (+ t i)))))
                        28.0 (m/rainbow i 12.0)))
      (finally (rl/end-mode-2d)))
    (rl/draw-text (str "world (" (int (:x params)) ", " (int (:y params)) ")"
                       "   WASD / arrows to move")
                  20 50 20 rl/YELLOW)))

(defn- event-log
  "Pure: append an event label and keep the last six."
  [events label]
  (vec (take 6 (cons label events))))

(defn update-events
  [state _]
  (let [events (:events (:params state))
        events (if (rl/is-key-pressed rl/KEY-SPACE) (event-log events "press SPACE") events)
        events (if (rl/is-key-released rl/KEY-SPACE) (event-log events "release SPACE") events)
        events (if (rl/is-key-pressed-repeat rl/KEY-SPACE) (event-log events "repeat SPACE") events)]
    (assoc state :params {:events events})))

(defn draw-events!
  [{:keys [params]}]
  (rl/draw-text "IsKeyPressed / IsKeyReleased / IsKeyPressedRepeat" 20 50 18 rl/WHITE)
  (rl/draw-text "hold SPACE to see the difference" 20 80 16 rl/LIGHTGRAY)
  (doseq [[i event] (map-indexed vector (:events params))]
    (rl/draw-text (str i ": " event) 30 (+ 130 (* i 36)) 22
                  (if (= i 0) rl/YELLOW rl/LIGHTGRAY))))

(defn- flag-rows
  "Pure: window flags as label/value pairs."
  [p]
  [["FLAG_WINDOW_RESIZABLE" (:resizable? p)]
   ["FLAG_WINDOW_HIGHDPI" (:highdpi? p)]
   ["FLAG_WINDOW_ALWAYS_RUN" (:always-run? p)]
   ["screen" (str (:w p) "x" (:h p))]])

(defn update-flags
  [state _]
  (assoc state :params
         {:resizable? (rl/is-window-state rl/FLAG-WINDOW-RESIZABLE)
          :highdpi? (rl/is-window-state rl/FLAG-WINDOW-HIGHDPI)
          :always-run? (rl/is-window-state rl/FLAG-WINDOW-ALWAYS-RUN)
          :w (rl/get-screen-width) :h (rl/get-screen-height)}))

(defn draw-flags!
  [{:keys [params]}]
  (rl/draw-text "window flags / state queries" 20 50 20 rl/WHITE)
  (doseq [[i [label value]] (map-indexed vector (flag-rows params))]
    (rl/draw-text (str label ": " value) 30 (+ 100 (* i 38)) 20 rl/YELLOW)))

(defn update-screenshot
  [state _]
  (let [p (:params state)]
    (if (rl/is-key-pressed rl/KEY-S)
      (let [path "l14-frame.png"]
        (try (rl/take-screenshot path) (catch Throwable _ nil))
        (assoc state :params (assoc p :path path :count (inc (:count p)))))
      state)))

(defn draw-screenshot!
  [{:keys [params]}]
  (rl/draw-text "TakeScreenshot writes the current framebuffer to PNG" 20 50 18 rl/WHITE)
  (rl/draw-rectangle 120 130 560 230 rl/DARKGRAY)
  (rl/draw-rectangle-lines 120 130 560 230 rl/LIGHTGRAY)
  (rl/draw-text "press S to capture this frame" 250 235 24 rl/YELLOW)
  (rl/draw-text (str "last: " (or (:path params) "-") "   captures: " (:count params))
                20 400 20 rl/WHITE))

(def scenes
  [{:name "delta time" :source "core/core_delta_time"
    :params {:x -20.0 :vx 180.0} :update update-time :draw draw-time!}
   {:name "FPS control" :source "core/core_custom_frame_control"
    :params {:fps 60} :update update-fps :draw draw-fps!}
   {:name "render texture" :source "core/core_render_texture"
    :params {} :draw draw-render-texture!}
   {:name "blend modes" :source "textures/textures_blend_modes"
    :params {:mode rl/BLEND-ADDITIVE} :update update-blend :draw draw-blend!}
   {:name "letterbox" :source "core/core_window_letterbox"
    :params {} :draw draw-letterbox!}
   {:name "Camera2D" :source "core/core_2d_camera"
    :params {:x 400.0 :y 225.0} :update update-camera2d :draw draw-camera2d!}
   {:name "key events" :source "core/core_automation_events"
    :params {:events []} :update update-events :draw draw-events!}
   {:name "window flags" :source "core/core_window_flags"
    :params {:resizable? false :highdpi? false :always-run? false :w 0 :h 0}
    :update update-flags :draw draw-flags!}
   {:name "screenshot" :source "core/core_screen_recording"
    :params {:path nil :count 0} :update update-screenshot :draw draw-screenshot!}])

(showcase/defshowcase :l14
  {:title "Jolt + raylib - L14 core showcase"
   :background rl/RAYWHITE
   :setup setup-mini!
   :teardown teardown-mini!
   :footer "1-9: scene   [ ]: cycle   Q/W/E/T: blend   S: screenshot   P: pause"})

(comment
  (start!)
  (stop!)
  (rt/pause!)
  (showcase/select! 2)
  (rt/resume!))
