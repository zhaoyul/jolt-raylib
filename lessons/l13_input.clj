(ns l13-input
  "Lesson 13: the input/window showcase.

     jolt -m l13-input
     (require 'l13-input) (l13-input/start!) (l13-input/stop!)

   Nine scenes cover the core examples that do not need 3D or shaders: key
   state vs key events, mouse buttons/wheel, gamepad, gestures, monitor info,
   random sequences, delta time and scissor clipping. 1..9 switch scenes,
   [ / ] cycle, P pauses so (swap! rt/state ...) can edit any scene's :params,
   and F uses the shared fullscreen canvas."
  (:require [lesson.draw :as draw]
            [lesson.gfx :as gfx]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            [lesson.math :as m]
            [raylib.ffi :as rl]))

(defn- limited
  "Pure: add `x` to the front of a sequence, keeping at most `n` entries."
  [xs x n]
  (vec (take n (cons x xs))))

(defn- key-grid
  "Pure: labels and key codes drawn by the key-state scene."
  []
  [["LEFT" rl/KEY-LEFT] ["RIGHT" rl/KEY-RIGHT]
   ["UP" rl/KEY-UP] ["DOWN" rl/KEY-DOWN]
   ["SPACE" rl/KEY-SPACE] ["R" rl/KEY-R]
   ["A" rl/KEY-A] ["D" rl/KEY-D]
   ["W" rl/KEY-W] ["S" rl/KEY-S]])

(defn draw-key-state!
  [_]
  (rl/draw-text "held keys (IsKeyDown)" 20 50 20 rl/WHITE)
  (doseq [[i [label code]] (map-indexed vector (key-grid))]
    (let [col (mod i 5) row (quot i 5)
          x (+ 30 (* col 145)) y (+ 90 (* row 60))
          down? (rl/is-key-down code)]
      (rl/draw-rectangle x y 130 44 (if down? rl/GREEN rl/DARKGRAY))
      (rl/draw-rectangle-lines x y 130 44 rl/LIGHTGRAY)
      (rl/draw-text label (+ x 12) (+ y 12) 20
                    (if down? rl/BLACK rl/WHITE)))))

(defn- drain-codes
  "Pure given `read!`: drain raylib's edge-triggered queues until zero."
  [read!]
  (loop [acc []]
    (let [code (int (read!))]
      (if (zero? code) acc (recur (conj acc code))))))

(defn update-key-events
  [state _]
  (let [codes (drain-codes rl/get-key-pressed)
        chars (drain-codes rl/get-char-pressed)
        p (:params state)]
    (assoc state :params
           (assoc p
                  :codes (limited (:codes p) (vec codes) 6)
                  :chars (limited (:chars p) (vec chars) 8)
                  :last (or (first codes) (:last p) 0)))))

(defn draw-key-events!
  [{:keys [params]}]
  (rl/draw-text "GetKeyPressed / GetCharPressed" 20 50 20 rl/WHITE)
  (rl/draw-text (str "last code: " (:last params)
                     "   char: " (char (or (first (:chars params)) 32)))
                20 85 22 rl/YELLOW)
  (rl/draw-text (str "codes: " (pr-str (:codes params))) 20 130 18 rl/LIGHTGRAY)
  (rl/draw-text (str "chars: " (pr-str (:chars params))) 20 160 18 rl/LIGHTGRAY)
  (rl/draw-text "type on the keyboard; queues drain once per frame" 20 200 16 rl/GRAY))

(defn- append-trail
  "Pure: keep a short polyline of recent mouse positions."
  [trail [x y]]
  (if (and (seq trail) (< (m/length (m/v- [x y] (last trail))) 6.0))
    trail
    (limited trail [x y] 24)))

(defn update-mouse
  [state _]
  (let [pos (gfx/mouse-pos)]
    (assoc state :params
           {:pos pos
            :trail (append-trail (:trail (:params state)) pos)
            :down? (rl/is-mouse-button-down rl/MOUSE-LEFT)
            :pressed? (rl/is-mouse-button-pressed rl/MOUSE-LEFT)})))

(defn draw-mouse!
  [{:keys [params]}]
  (let [[x y] (:pos params)
        pts (mapv (fn [[px py]] [px py]) (:trail params))]
    (rl/draw-text "mouse: viewport-mapped position, buttons and trail" 20 50 18 rl/WHITE)
    (when (>= (count pts) 2) (draw/draw-spline! :catmull-rom pts 3.0 rl/SKYBLUE))
    (rl/draw-circle (int x) (int y) 12.0 (if (:down? params) rl/RED rl/YELLOW))
    (rl/draw-circle-lines (int x) (int y) 20.0 rl/WHITE)
    (rl/draw-text (str "x=" (int x) " y=" (int y)
                       "  down=" (boolean (:down? params))
                       "  pressed=" (boolean (:pressed? params)))
                  20 90 20 rl/YELLOW)))

(defn update-wheel
  [state _]
  (let [wheel (rl/get-mouse-wheel-move)
        p (:params state)
        size (m/clamp (+ (:size p) (* wheel 5.0)) 8.0 90.0)]
    (assoc state :params (assoc p :size size :wheel wheel :pos (gfx/mouse-pos)))))

(defn draw-wheel!
  [{:keys [params]}]
  (let [[x y] (:pos params)]
    (rl/draw-text "mouse wheel changes the radius" 20 50 20 rl/WHITE)
    (rl/draw-circle (int x) (int y) (float (:size params)) rl/ORANGE)
    (rl/draw-circle-lines (int x) (int y) (float (+ (:size params) 8.0)) rl/WHITE)
    (rl/draw-text (str "radius " (int (:size params)) "   wheel " (:wheel params))
                  20 90 20 rl/YELLOW)))

(defn- gamepad-summary
  "Pure: turn the polled gamepad numbers into drawable label/value pairs."
  [p]
  [["available" (boolean (:available? p))]
   ["axis X" (:axis-x p)]
   ["axis Y" (:axis-y p)]
   ["button A" (boolean (:button? p))]])

(defn update-gamepad
  [state _]
  (let [available? (rl/is-gamepad-available 0)]
    (assoc state :params
           {:available? available?
            :axis-x (if available? (rl/get-gamepad-axis-movement 0 0) 0.0)
            :axis-y (if available? (rl/get-gamepad-axis-movement 0 1) 0.0)
            :button? (and available? (rl/is-gamepad-button-down 0 0))})))

(defn draw-gamepad!
  [{:keys [params]}]
  (rl/draw-text "gamepad: is available / axis / button" 20 50 20 rl/WHITE)
  (doseq [[i [label value]] (map-indexed vector (gamepad-summary params))]
    (rl/draw-text (str label ": " value) 40 (+ 100 (* i 36)) 22
                  (if (:available? params) rl/YELLOW rl/GRAY)))
  (draw/with-v2 [pad [620 220]]
    (rl/draw-circle-v pad 62.0 rl/DARKGRAY)
    (rl/draw-circle-lines-v pad 62.0 rl/LIGHTGRAY))
  (rl/draw-circle (+ 620 (int (* 40.0 (:axis-x params))))
                  (+ 220 (int (* 40.0 (:axis-y params))))
                  12.0 (if (:button? params) rl/RED rl/GREEN)))

(defn- gesture-name
  "Pure: GESTURE_* id -> a readable label."
  [id]
  (case id
    1 "TAP" 2 "DOUBLE TAP" 4 "HOLD" 8 "DRAG" 16 "SWIPE RIGHT"
    32 "SWIPE LEFT" 64 "SWIPE UP" 128 "SWIPE DOWN" 256 "PINCH IN"
    512 "PINCH OUT" "NONE"))

(defn update-gestures
  [state _]
  (assoc state :params
         {:touch-count (rl/get-touch-point-count)
          :gesture (rl/get-gesture-detected)
          :hold (rl/get-gesture-hold-duration)
          :mouse (gfx/mouse-pos)}))

(defn draw-gestures!
  [{:keys [params]}]
  (rl/draw-text "gestures: touch API, with mouse fallback on desktop" 20 50 20 rl/WHITE)
  (rl/draw-text (str "touch points: " (:touch-count params)
                     "   gesture: " (gesture-name (:gesture params))
                     "   hold: " (float (:hold params)))
                20 90 20 rl/YELLOW)
  (let [[x y] (:mouse params)]
    (rl/draw-circle (int x) (int y) 16.0 rl/SKYBLUE)
    (rl/draw-text "move/click here (mouse stands in for a touch)" 20 150 16 rl/LIGHTGRAY)))

(defn- monitor-info
  "Pure: format the monitor snapshot for the HUD."
  [{:keys [count current width height fps]}]
  [["monitors" count] ["current" current]
   ["current size" (str width "x" height)] ["fps" fps]])

(defn update-monitor
  [state _]
  (let [current (rl/get-current-monitor)
        w (if (pos? (rl/get-monitor-count)) (rl/get-monitor-width current) 0)
        h (if (pos? (rl/get-monitor-count)) (rl/get-monitor-height current) 0)]
    (assoc state :params
           {:count (rl/get-monitor-count) :current current
            :width w :height h :fps (rl/get-fps)})))

(defn draw-monitor!
  [{:keys [params]}]
  (rl/draw-text "window / monitor queries" 20 50 20 rl/WHITE)
  (doseq [[i [label value]] (map-indexed vector (monitor-info params))]
    (rl/draw-text (str label ": " value) 40 (+ 100 (* i 36)) 22 rl/YELLOW)))

(defn- random-values
  "Pure: turn a seed into five bar heights without touching the global RNG."
  [seed]
  (mapv (fn [i] (int (+ 20 (* 160.0 (m/hash2 seed i))))) (range 12)))

(defn update-random
  [state _]
  (let [p (:params state)]
    (if (rl/is-key-pressed rl/KEY-R)
      (let [seed (int (mod (rl/get-time) 100000.0))]
        (rl/set-random-seed seed)
        (assoc state :params
               {:seed seed :values (random-values seed)
                :sample (rl/get-random-value 0 100)}))
      (assoc state :params (assoc p :sample (rl/get-random-value 0 100))))))

(defn draw-random!
  [{:keys [params t]}]
  (rl/draw-text "SetRandomSeed / GetRandomValue / GetTime / frame time" 20 50 18 rl/WHITE)
  (dotimes [i (count (:values params))]
    (let [h (nth (:values params) i)]
      (rl/draw-rectangle (+ 30 (* i 60)) (- 360 h) 44 h
                         (m/rainbow (+ t (* i 0.2)) 6.0))))
  (rl/draw-text (str "seed " (:seed params) "  sample " (:sample params)
                     "  t " (float t) "s  dt " (float (rl/get-frame-time)))
                20 390 18 rl/YELLOW))

(defn- scissor-box
  "Pure: the clipping rectangle follows a slow orbit."
  [t]
  (let [x (+ 300.0 (* 160.0 (Math/cos t)))
        y (+ 215.0 (* 90.0 (Math/sin (* 1.3 t))))]
    [(int (- x 130)) (int (- y 90)) 260 180]))

(defn draw-scissor!
  [{:keys [t]}]
  (rl/draw-text "BeginScissorMode clips every draw inside the box" 20 50 18 rl/WHITE)
  (dotimes [i 24]
    (rl/draw-circle (+ 60 (* i 30)) (+ 240 (* 12 (Math/sin (+ t i))))
                    14.0 (m/rainbow i 24.0)))
  (let [[x y w h] (scissor-box t)]
    (rl/begin-scissor-mode x y w h)
    (try
      (rl/draw-rectangle x y w h (rl/rgba 0 0 0 70))
      (dotimes [i 12]
        (rl/draw-circle (+ x (int (* w (m/hash2 i 1))))
                        (+ y (int (* h (m/hash2 i 2))))
                        18.0 (m/rainbow (+ i t) 8.0)))
      (finally (rl/end-scissor-mode)))
    (rl/draw-rectangle-lines x y w h rl/WHITE)))

(def scenes
  [{:name "key state" :source "core/core_input_keys"
    :params {} :draw draw-key-state!}
   {:name "key events" :source "core/core_input_keys"
    :params {:codes [] :chars [] :last 0}
    :update update-key-events :draw draw-key-events!}
   {:name "mouse" :source "core/core_input_mouse"
    :params {:pos [400.0 225.0] :trail [] :down? false :pressed? false}
    :update update-mouse :draw draw-mouse!}
   {:name "wheel" :source "core/core_input_mouse_wheel"
    :params {:size 30.0 :wheel 0.0 :pos [400.0 225.0]}
    :update update-wheel :draw draw-wheel!}
   {:name "gamepad" :source "core/core_input_gamepad"
    :params {:available? false :axis-x 0.0 :axis-y 0.0 :button? false}
    :update update-gamepad :draw draw-gamepad!}
   {:name "gestures" :source "core/core_input_gestures"
    :params {:touch-count 0 :gesture 0 :hold 0.0 :mouse [400.0 225.0]}
    :update update-gestures :draw draw-gestures!}
   {:name "monitors" :source "core/core_monitor_detector"
    :params {:count 0 :current 0 :width 0 :height 0 :fps 0}
    :update update-monitor :draw draw-monitor!}
   {:name "random/time" :source "core/core_random_values"
    :params {:seed 0 :values (random-values 0) :sample 0}
    :update update-random :draw draw-random!}
   {:name "scissor" :source "core/core_scissor_test"
    :params {} :draw draw-scissor!}])

(showcase/defshowcase :l13
  {:title "Jolt + raylib - L13 input & window showcase"
   :background rl/DARKGRAY
   :footer "1-9: scene   [ ]: cycle   R: reseed(random scene)   P: pause"})

(comment
  (start!)
  (stop!)
  (rt/pause!)
  (showcase/select! 2)
  (showcase/params! assoc :size 60.0)
  (rt/resume!))
