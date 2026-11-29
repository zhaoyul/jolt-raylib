(ns l01-window
  "Lesson 1: the real raylib loop, then the shared skeleton.

    jolt -m l01-window                    ; standalone: runs `raw-loop!`

    ;; REPL (do not call raw-loop! here, it blocks nREPL):
    (require 'l01-window)
    (l01-window/start!)                   ; returns immediately, opens a window
    (l01-window/stop!)                    ; closes it

  Read `raw-loop!` first. That is InitWindow / BeginDrawing / EndDrawing /
  CloseWindow, the shape every later lesson hides inside `lesson.runtime`.

  Homework: draw a line with `rl/draw-line`; replace `(float 60)` with `60`
  and read the FFI error; extra credit — bind DrawPixel (see README intern)."
  (:require [raylib.ffi :as rl]
            [lesson.runtime :as rt]))

(defn draw!
  "Three static drawings. Used by both `raw-loop!` and the runtime skeleton."
  [_]
  (rl/draw-rectangle 100 100 220 120 rl/SKYBLUE)
  (rl/draw-circle 500 165 (float 60) rl/ORANGE)
  (rl/draw-text "Hello from Jolt + raylib!" 180 290 24 rl/DARKGRAY))

(defn raw-loop!
  "The actual raylib game loop, with no `lesson.runtime`.
   `jolt -m l01-window` runs this so the first command still shows
   InitWindow → draw → CloseWindow."
  []
  (rl/init-window 800 450 "Jolt + raylib - lesson 1")
  (when-not (rl/is-window-ready)
    (throw (ex-info "raylib could not open a window"
                    {:display (System/getenv "DISPLAY")})))
  (rl/set-target-fps 60)
  (try
    (while (not (rl/window-should-close))
      (rl/begin-drawing)
      (try
        (rl/clear-background rl/RAYWHITE)
        (draw! nil)
        (rl/draw-text "raw loop: InitWindow / BeginDrawing / EndDrawing"
                      20 20 16 rl/GRAY)
        (finally
          (rl/end-drawing))))
    (finally
      (rl/close-window))))

(rt/deflesson :l01
  {:title "Jolt + raylib - lesson 1"
   :draw #'draw!
   :footer "ESC or close button to quit"})

(defn -main
  "CLI entry: the raw loop, so lesson 1 still teaches the frame cycle."
  [& _]
  (raw-loop!)
  (shutdown-agents))

(comment
  (start!)
  (rt/status)
  (rt/start! :l02)
  (stop!)
  )
