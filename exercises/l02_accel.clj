(ns exercises.l02-accel
  "L02 homework: acceleration instead of constant 320.0 px/s.

   (load-file \"exercises/l02_accel.clj\")
   (exercises.l02-accel/move {:x 370.0 :vx 0.0} 0.016 1)

   When this matches what you want, copy the body into l02-input/update-state!." )

(def max-speed 480.0)
(def accel 900.0)
(def friction 600.0)

(defn move
  "Pure: `dir` is -1, 0 or 1. Integrate velocity then position.
   TODO: implement; the signature is the homework."
  [s dt dir]
  (throw (ex-info "TODO: accelerate while a key is held, decay when dir is 0"
                  {:s s :dt dt :dir dir})))
