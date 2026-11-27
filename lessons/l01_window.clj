(ns l01-window
  "Lesson 1: window, frame loop, and a few shapes.

    jolt -m l01-window                    ; standalone

    ;; REPL (the intended way):
    (require 'l01-window)
    (l01-window/start!)                   ; returns immediately, opens a window
    (l01-window/stop!)                    ; closes it

  The loop and the whole window lifecycle live in `lesson.runtime`; this file
  only says what to draw. ESC / the close button quits too."
  (:require [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(defn draw!
  "The only lesson-specific part of L01: three static drawings."
  [_]
  (rl/draw-rectangle 100 100 220 120 rl/SKYBLUE)
  (rl/draw-circle 500 165 (float 60) rl/ORANGE)
  (rl/draw-text "Hello from Jolt + raylib!" 180 290 24 rl/DARKGRAY))

(runtime/deflesson :l01
  {:title "Jolt + raylib - lesson 1"
   :draw draw!
   :footer "ESC or close button to quit"})
