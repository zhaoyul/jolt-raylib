(ns l01-window
  "Lesson 1: open a window, run the frame loop, draw something.

  Run from the project root:
    jolt -m l01-window

  Press ESC or click the window's close button to quit."
  (:require [raylib.ffi :as rl]))

(defn -main [& _]
  (rl/init-window 800 450 "Jolt + raylib - lesson 1")
  (rl/set-target-fps 60)
  ;; The window must be closed even if a frame throws.
  (try
    (while (not (rl/window-should-close))
      (rl/begin-drawing)
      (rl/clear-background rl/RAYWHITE)
      (rl/draw-rectangle 100 100 220 120 rl/SKYBLUE)
      (rl/draw-circle 500 165 (float 60) rl/ORANGE)
      (rl/draw-text "Hello from Jolt + raylib!" 180 290 24 rl/DARKGRAY)
      (rl/draw-text "ESC to quit" 330 340 16 rl/GRAY)
      (rl/end-drawing))
    (finally
      (rl/close-window))))



(-main)
