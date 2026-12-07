(ns lesson.runtime
  "The one game loop every lesson shares.

  raylib has one window per process, so this namespace owns exactly one game
  session: window, state atom, OS thread and frame loop. A lesson only supplies
  a spec map (title, initial state, update, draw) through `deflesson`.

  The loop re-reads the spec from the registry on *every* frame, so reloading
  a lesson file in CIDER / the REPL changes a running lesson in place.

  A spec may carry `:setup` / `:teardown`: they run after the window exists and
  just before it closes, so GPU resources (textures) have a context and are
  released on `stop!` as well as on ESC / the close button.

    (require '[lesson.runtime :as rt] 'l02-input)
    (rt/start! :l02)      ; or (l02-input/start!)
    (rt/status)           ; {:lesson :l02 :running true :paused false :state {...}}
  (rt/pause!)           ; freeze update; drawing keeps running
  (swap! rt/state assoc :x 100.0) ; visible on the next frame
  (rt/resume!)          ; or press P again
  (rt/stop!)            ; or (l02-input/stop!)

  `jolt -m lNN-xxx` calls the generated -main, which blocks until the window
  closes and then exits. ESC / the close button quits every lesson. F toggles
  fullscreen everywhere: lessons keep drawing at their virtual resolution into
  a render texture, and the runtime scales it to fit the real window with a
  uniform, letterboxed transform; mouse input is mapped back the same way.
  P freezes `update` but not `draw`, so REPL edits to `state` show up on the
  next frame; press P to resume."
  (:require [jolt.ffi :as ffi]
            [jolt.host :as host]
            [lesson.viewport :as viewport]
            [raylib.ffi :as rl]))

;; ---------------------------------------------------------------------------
;; Lesson registry
;; ---------------------------------------------------------------------------

(defonce specs (atom {}))

(defn register!
  "Store a lesson spec under `id`. Reloading a lesson file re-registers it, and
   the next frame of an already running lesson picks up the new spec."
  [id spec]
  (swap! specs assoc id spec)
  id)

(def default-spec
  {:width 800
   :height 450
   :fps 60
   :background rl/RAYWHITE
   :initial-state nil
   :update (fn [state _] state)
   :draw (fn [_] nil)
   :footer nil
   :setup (fn [] ::no-resource)
   :teardown (fn [_] nil)})

(defn spec
  "The current, defaults-filled spec for `id`."
  [id]
  (merge default-spec (get @specs id)))

;; ---------------------------------------------------------------------------
;; The one game session
;; ---------------------------------------------------------------------------

(defonce state (atom nil))
(defonce paused? (atom false))
(defonce running? (atom false))
(defonce game-thread (atom nil))
(defonce current-id (atom nil))
(defonce last-error (atom nil))
(defonce render-target (atom nil))

(defn pause!
  "REPL equivalent of the P key: stop calling the lesson update function.
   Drawing keeps running, so a swap! on state is visible right away."
  []
  (reset! paused? true)
  :paused)

(defn resume!
  "REPL equivalent of pressing P again: start calling update once more."
  []
  (reset! paused? false)
  :running)

(defn toggle-pause!
  "Used by the P key and available from the REPL for scripts."
  []
  (if @paused? (resume!) (pause!)))

(defn status
  "REPL-friendly snapshot. Never deref game-thread here: that would block."
  []
  {:lesson @current-id
   :running @running?
   :paused @paused?
   :state @state
   :error (when-let [e @last-error] (or (.getMessage e) (str e)))})

(defn inspect
  "Compact REPL snapshot for a running lesson: who, flags, error and the keys
   of the shared state atom (plus scene/time for showcases). Like `status`,
   it never dereferences the game thread."
  []
  (let [snapshot (status)
        st (:state snapshot)]
    (cond-> {:lesson (:lesson snapshot)
             :running (:running snapshot)
             :paused (:paused snapshot)
             :error (:error snapshot)
             :state-keys (when (map? st) (vec (keys st)))}
      (map? st) (assoc :scene (:scene st) :t (:t st)))))

(defn draw-centered-text!
  "Draw text centered horizontally, measuring it first (raylib MeasureText)."
  [text y size color]
  (let [w (rl/measure-text text size)]
    (rl/draw-text text
                  (int (/ (- (rl/get-screen-width) w) 2.0))
                  (int y)
                  size
                  color)))

(defn draw-paused-banner!
  "Dim the virtual canvas and show why the world is frozen. Drawn after the
   lesson so REPL edits are still visible behind the tint."
  [width height]
  (let [text "PAUSED - edit rt/state in nREPL, P to resume"
        size 18
        w (rl/measure-text text size)
        x (int (/ (- (double width) (double w)) 2.0))
        y (int (- (/ (double height) 2.0) 16.0))]
    (rl/draw-rectangle 0 0 (int width) (int height) (rl/rgba 8 12 18 110))
    (rl/draw-rectangle (- x 12) (- y 10) (+ w 24) 38 (rl/rgba 8 12 18 210))
    (rl/draw-text text x y size rl/WHITE)))

(defn draw-error-banner!
  "Show the last caught error inside the virtual canvas. A frame error used to
   be visible only in (rt/status); now the window tells the same story."
  [width height]
  (when-let [message (:error (status))]
    (let [text (str "ERROR: " message)
          text (if (> (count text) 96) (str (subs text 0 93) "...") text)
          size 14
          y (- (int height) 62)]
      (rl/draw-rectangle 0 y (int width) 32 (rl/rgba 120 0 0 225))
      (rl/draw-text text 8 (+ y 8) size rl/WHITE))))

(defn handle-fullscreen-key!
  "Global key shared by every lesson: F toggles fullscreen. raylib restores the
   window's previous size and position when toggling back; the render-target
   blit below adapts to the new size on the next frame."
  []
  (when (rl/is-key-pressed rl/KEY-F)
    (rl/toggle-fullscreen)))

(defn handle-pause-key!
  "Global key shared by every lesson: P freezes update but keeps drawing,
   so nREPL edits to state are visible on the next frame."
  []
  (when (rl/is-key-pressed rl/KEY-P)
    (toggle-pause!)))

(defn- setup-render-target!
  "Allocate the RenderTexture2D once the window (and its GL context) exists."
  [width height]
  (let [rt (ffi/alloc rl/render-texture-layout)]
    (rl/load-render-texture rt (int width) (int height))
    (reset! render-target rt)
    rt))

(defn- teardown-render-target!
  "Release the GPU target and our struct storage before the window closes."
  []
  (when-let [rt @render-target]
    (try (rl/unload-render-texture rt) (catch Throwable _ nil))
    (try (ffi/free rt) (catch Throwable _ nil))
    (reset! render-target nil))
  :released)

(defn- draw-scaled!
  "Blit the virtual canvas to the physical window, centred with black bars."
  [rt virtual-width virtual-height]
  (let [{:keys [scale offset-x offset-y]} @viewport/view
        tex-id (ffi/read-field rt rl/render-texture-layout [:texture :id])
        tex-width (ffi/read-field rt rl/render-texture-layout [:texture :width])
        tex-height (ffi/read-field rt rl/render-texture-layout [:texture :height])
        mipmaps (ffi/read-field rt rl/render-texture-layout [:texture :mipmaps])
        format (ffi/read-field rt rl/render-texture-layout [:texture :format])
        dest-width (* virtual-width scale)
        dest-height (* virtual-height scale)]
    (ffi/with-layout [tex rl/texture-layout]
      (ffi/write-field tex rl/texture-layout :id tex-id)
      (ffi/write-field tex rl/texture-layout :width tex-width)
      (ffi/write-field tex rl/texture-layout :height tex-height)
      (ffi/write-field tex rl/texture-layout :mipmaps mipmaps)
      (ffi/write-field tex rl/texture-layout :format format)
      (ffi/with-layout [src rl/rectangle-layout]
        ;; raylib render textures have a bottom-left GL origin; a negative
        ;; source height makes DrawTexturePro flip them upright.
        (ffi/write-field src rl/rectangle-layout :x (float 0.0))
        (ffi/write-field src rl/rectangle-layout :y (float 0.0))
        (ffi/write-field src rl/rectangle-layout :width (float tex-width))
        (ffi/write-field src rl/rectangle-layout :height (float (- tex-height)))
        (ffi/with-layout [dst rl/rectangle-layout]
          (ffi/write-field dst rl/rectangle-layout :x (float offset-x))
          (ffi/write-field dst rl/rectangle-layout :y (float offset-y))
          (ffi/write-field dst rl/rectangle-layout :width (float dest-width))
          (ffi/write-field dst rl/rectangle-layout :height (float dest-height))
          (ffi/with-layout [origin rl/vector2-layout]
            (ffi/write-field origin rl/vector2-layout :x (float 0.0))
            (ffi/write-field origin rl/vector2-layout :y (float 0.0))
            (rl/draw-texture-pro tex src dst origin (float 0.0) rl/WHITE)))))))

(defn- draw-virtual-frame!
  "Run a lesson draw fn with get-screen-* reporting the virtual canvas,
   even though the real window may be fullscreen. A paused frame still draws;
   it just adds a banner and a resume hint to the shared footer."
  [cfg state]
  (let [width (get cfg :width 800)
        height (get cfg :height 450)]
    (with-redefs [rl/get-screen-width (fn [] width)
                  rl/get-screen-height (fn [] height)]
      ((:draw cfg) state)
      (when @paused?
        (draw-paused-banner! width height))
      (draw-error-banner! width height)
      (when-let [footer (:footer cfg)]
        (draw-centered-text! (str footer "   F: fullscreen   "
                                  (if @paused? "P: resume" "P: pause"))
                             (- height 28) 16 rl/GRAY)))))

(defn- step-state!
  "One frame of the lesson update, unless paused. compare-and-set! means a
   REPL edit during the frame wins: we draw the current atom value instead
   of overwriting it with a stale one."
  [cfg dt]
  (if @paused?
    @state
    (let [before @state
          next-state ((:update cfg) before dt)]
      (if (compare-and-set! state before next-state)
        next-state
        @state))))

(defn- frame! [cfg]
  (handle-fullscreen-key!)
  (handle-pause-key!)
  (let [width (get cfg :width 800)
        height (get cfg :height 450)
        dt (double (rl/get-frame-time))
        s (step-state! cfg dt)]
    (viewport/update! width height
                      (rl/get-screen-width) (rl/get-screen-height))
    (rl/begin-drawing)
    (if-let [rt @render-target]
      (do
        (rl/begin-texture-mode rt)
        (rl/clear-background (:background cfg))
        (draw-virtual-frame! cfg s)
        (rl/end-texture-mode)
        (rl/clear-background rl/BLACK)
        (draw-scaled! rt width height))
      ;; No GL target (tests, or a failed setup): draw straight to the window.
      (do
        (rl/clear-background (:background cfg))
        (draw-virtual-frame! cfg s)))
    (rl/end-drawing)))

(defn- prepare-session!
  "Validate `id` and atomically claim the single running game session."
  [id]
  (when-not (contains? @specs id)
    (throw (ex-info "Unknown lesson id" {:id id :known (keys @specs)})))
  (when (compare-and-set! running? false true)
    (reset! last-error nil)
    (reset! render-target nil)
    (reset! paused? false)
    (reset! current-id id)
    (reset! state (:initial-state (spec id)))
    true))

(defn- run-loop!
  "Open the raylib window, run the frame loop until stopped or closed, and
   tear down GPU resources before closing. Must run on the OS main thread on
   macOS (Cocoa/GLFW)."
  [id]
  (let [{:keys [title width height fps setup teardown]} (spec id)
        opened? (atom false)
        resource (atom ::no-resource)]
    (try
      (rl/init-window width height title)
      ;; raylib silently refuses to open a window when there is no
      ;; X11 display (e.g. an nREPL started without DISPLAY). Fail
      ;; loudly instead of exiting the loop on frame one.
      (when-not (rl/is-window-ready)
        (throw (ex-info "raylib could not open a window"
                        {:lesson id :display (System/getenv "DISPLAY")})))
      (reset! opened? true)
      (rl/set-target-fps fps)
      ;; GPU resources need a live window; release them before it closes.
      (setup-render-target! width height)
      (reset! resource (setup))
      ;; ESC / close button ends the loop too, not just stop!.
      ;; A broken frame must not silently close the window:
      ;; record it, keep drawing and show it on the canvas.
      (while (and @running? (not (rl/window-should-close)))
        (try
          (frame! (spec id))
          (catch Throwable t
            (let [message (or (.getMessage t) (str t))]
              (when-not (= message (:error (status)))
                (reset! last-error t)
                (println "Lesson frame error:" message))))))
      (catch Throwable t
        (reset! last-error t)
        (println "Lesson runtime error:" t))
      (finally
        (teardown-render-target!)
        (when-not (= ::no-resource @resource)
          (try (teardown @resource) (catch Throwable _ nil)))
        (when @opened?
          (try (rl/close-window) (catch Throwable _ nil)))
        (reset! running? false)
        (reset! paused? false)))))

(defn start!
  "Start lesson `id` asynchronously on the OS main thread via
   `jolt.host/call-on-main-thread-async` (which `jolt nrepl-server` pumps on
   thread 0) and return a promise immediately. Never deref the returned handle
   from the REPL; use `stop!`."
  [id]
  (when (prepare-session! id)
    (let [done (promise)]
      (reset! game-thread done)
      (host/call-on-main-thread-async
       (fn []
         (try
           (run-loop! id)
           (finally
             (deliver done :stopped)))))
      done)))

(defn stop!
  "Ask the loop to finish, join its thread/handle, and leave a clean state."
  []
  (reset! running? false)
  (reset! paused? false)
  (when-let [t @game-thread]
    (try
      @t
      (catch Throwable _ nil))
    (reset! game-thread nil))
  :stopped)

(defn run-lesson!
  "CLI entry: run the lesson loop directly on the calling (main) thread until
   the window closes, then exit."
  [id]
  (when (prepare-session! id)
    (try
      (run-loop! id)
      (finally
        (shutdown-agents)))))

(defmacro deflesson
  "Register a lesson spec and generate `start!`, `stop!` and `-main` in the
   calling namespace; all three just delegate here."
  [id spec]
  `(do
     (register! ~id ~spec)
     (defn start! [] (lesson.runtime/start! ~id))
     (defn stop! [] (lesson.runtime/stop!))
     (defn -main [& _] (lesson.runtime/run-lesson! ~id))))
