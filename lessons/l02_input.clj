(ns l02-input
  "Lesson 2: input, frame-time movement, and a REPL-friendly game loop.

  Two ways to run it:

    jolt -m l02-input              ; plain blocking program, like L01

    ;; in CIDER connected to `jolt nrepl-server`:
    (require 'l02-input)
    (l02-input/start!)             ; opens the window on a background thread
    (l02-input/stop!)              ; closes it; safe to call repeatedly

  LEFT/RIGHT move the square continuously. R resets it once per press."
  (:require [raylib.ffi :as rl]))

(def initial-state {:x 370.0 :y 195.0 :resets 0})

(defonce state (atom initial-state))
(defonce running? (atom false))
(defonce game-thread (atom nil))

(defn- draw-frame!
  "One frame. Read input as state/edges, update the atom, then draw."
  []
  (let [dt (double (rl/get-frame-time))
        s @state
        dir (cond (rl/is-key-down rl/KEY-LEFT) -1
                  (rl/is-key-down rl/KEY-RIGHT) 1
                  :else 0)
        next-x (+ (:x s) (* 320.0 dir dt))]
    (swap! state assoc :x (max 20.0 (min 720.0 next-x)))
    ;; Edge-triggered: one reset per physical press, no OS-repeat flood.
    (when (rl/is-key-pressed rl/KEY-R)
      (swap! state (fn [m] (assoc m :x 370.0 :resets (inc (:resets m))))))
    (rl/begin-drawing)
    (rl/clear-background rl/RAYWHITE)
    (let [{:keys [x y resets]} @state]
      (rl/draw-rectangle (int x) (int y) 60 60 rl/BLUE)
      (rl/draw-text (str "resets: " resets) 20 20 20 rl/DARKGRAY))
    (rl/draw-text "LEFT/RIGHT: hold to move   R: reset once" 130 390 18 rl/GRAY)
    (rl/end-drawing)))

(defn start!
  "Open the window and run the loop on a real OS thread.

  FFI calls pin a fiber's carrier, so this uses `future` (a real thread), not
  a fiber. Calling start! twice while running is a no-op. Returns the future
  immediately; deref it only in -main (never in the REPL)."
  []
  (when (compare-and-set! running? false true)
    (reset! state initial-state)
    (let [opened? (atom false)
          t (future
              (try
                (rl/init-window 800 450 "Jolt + raylib - lesson 2")
                (reset! opened? true)
                (rl/set-target-fps 60)
                (while @running?
                  (draw-frame!))
                (finally
                  (when @opened?
                    (try (rl/close-window) (catch Throwable _ nil)))
                  (reset! running? false))))]
      (reset! game-thread t)
      t)))

(defn stop!
  "Ask the loop to finish, wait for close-window, and join the thread."
  []
  (reset! running? false)
  (when-let [t @game-thread]
    (try
      @t
      (catch Throwable _ nil))
    (reset! game-thread nil))
  :stopped)

;;
;; 直接 eval (-main) 会阻塞 nREPL 请求线程，结尾的 shutdown-agents 还会关掉服务器线程
(defn -main [& _]
  (start!)
  @(deref game-thread)
  (shutdown-agents))

(comment
  (start!)
  (stop!)
  )
