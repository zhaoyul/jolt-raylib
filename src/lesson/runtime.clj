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
    (rt/status)           ; {:lesson :l02 :running true :state {...}}
    (rt/stop!)            ; or (l02-input/stop!)

  `jolt -m lNN-xxx` calls the generated -main, which blocks until the window
  closes and then exits. ESC / the close button now quits every lesson."
  (:require [raylib.ffi :as rl]))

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
(defonce running? (atom false))
(defonce game-thread (atom nil))
(defonce current-id (atom nil))
(defonce last-error (atom nil))

(defn status
  "REPL-friendly snapshot. Never deref game-thread here: that would block."
  []
  {:lesson @current-id
   :running @running?
   :state @state
   :error (when-let [e @last-error] (or (.getMessage e) (str e)))})

(defn draw-centered-text!
  "Draw text centered horizontally, measuring it first (raylib MeasureText)."
  [text y size color]
  (let [w (rl/measure-text text size)]
    (rl/draw-text text
                  (int (/ (- (rl/get-screen-width) w) 2.0))
                  (int y)
                  size
                  color)))

(defn- frame! [cfg]
  (let [dt (double (rl/get-frame-time))
        s ((:update cfg) @state dt)]
    (reset! state s)
    (rl/begin-drawing)
    (rl/clear-background (:background cfg))
    ((:draw cfg) s)
    (when-let [footer (:footer cfg)]
      (draw-centered-text! footer (- (:height cfg) 28) 16 rl/GRAY))
    (rl/end-drawing)))

(defn start!
  "Start lesson `id` on a real OS thread (FFI pins fibers, not fibers).
   Returns the future immediately; never deref it from the REPL. Repeated
   calls while running are a no-op."
  [id]
  (when-not (contains? @specs id)
    (throw (ex-info "Unknown lesson id" {:id id :known (keys @specs)})))
  (when (compare-and-set! running? false true)
    (reset! last-error nil)
    (let [{:keys [title width height fps setup teardown]} (spec id)
          opened? (atom false)
          resource (atom ::no-resource)]
      (reset! current-id id)
      (reset! state (:initial-state (spec id)))
      (let [t (future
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
                  (reset! resource (setup))
                  ;; ESC / close button ends the loop too, not just stop!.
                  (while (and @running? (not (rl/window-should-close)))
                    (frame! (spec id)))
                  (catch Throwable t
                    (reset! last-error t)
                    (println "Lesson runtime error:" t))
                  (finally
                    (when-not (= ::no-resource @resource)
                      (try (teardown @resource) (catch Throwable _ nil)))
                    (when @opened?
                      (try (rl/close-window) (catch Throwable _ nil)))
                    (reset! running? false))))]
        (reset! game-thread t)
        t))))

(defn stop!
  "Ask the loop to finish, join its thread, and leave a clean state."
  []
  (reset! running? false)
  (when-let [t @game-thread]
    (try
      @t
      (catch Throwable _ nil))
    (reset! game-thread nil))
  :stopped)

(defn run-lesson!
  "CLI entry: start, block until the window closes, then exit."
  [id]
  (start! id)
  @(deref game-thread)
  (shutdown-agents))

(defmacro deflesson
  "Register a lesson spec and generate `start!`, `stop!` and `-main` in the
   calling namespace; all three just delegate here."
  [id spec]
  `(do
     (register! ~id ~spec)
     (defn start! [] (lesson.runtime/start! ~id))
     (defn stop! [] (lesson.runtime/stop!))
     (defn -main [& _] (lesson.runtime/run-lesson! ~id))))
