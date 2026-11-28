(ns lesson.math
  "Pure math shared by the showcase scenes: easing, colour, vectors, noise and
   particle stepping. Nothing here touches raylib or an atom, so every helper
   can be called from the REPL while a lesson is paused."
  (:require [raylib.ffi :as rl]))

;; ---------------------------------------------------------------------------
;; Scalars
;; ---------------------------------------------------------------------------

(defn clamp [v lo hi] (max lo (min hi v)))
(defn lerp [a b t] (+ (* (double a) (- 1.0 (double t))) (* (double b) (double t))))
(defn fract [x] (- (double x) (Math/floor (double x))))
(defn deg->rad [d] (/ (* (double d) Math/PI) 180.0))
(defn rad->deg [r] (/ (* (double r) 180.0) Math/PI))
(defn smoothstep
  "Hermite ramp: 0 below `lo`, 1 above `hi`, smooth in between."
  [lo hi x]
  (let [t (clamp (/ (- (double x) (double lo)) (- (double hi) (double lo))) 0.0 1.0)]
    (* t t (- 3.0 (* 2.0 t)))))
(defn pingpong
  "Triangle wave in [0, span); useful for bouncing animation phases."
  [x span]
  (let [s (double span)
        p (mod (double x) (* 2.0 s))]
    (if (< p s) p (- (* 2.0 s) p))))

;; ---------------------------------------------------------------------------
;; Easing (the shapes/easings-* family, without the C header)
;; ---------------------------------------------------------------------------

(defn ease-in-quad    [t] (* t t))
(defn ease-out-quad   [t] (- 1.0 (* (- 1.0 t) (- 1.0 t))))
(defn ease-in-out-quad [t] (if (< t 0.5) (* 2.0 t t)
                              (- 1.0 (/ (* (- 2.0 (* 2.0 t)) (- 2.0 (* 2.0 t))) 2.0))))
(defn ease-in-cubic   [t] (* t t t))
(defn ease-out-cubic  [t] (- 1.0 (Math/pow (- 1.0 t) 3.0)))
(defn ease-in-sine    [t] (- 1.0 (Math/cos (/ (* t Math/PI) 2.0))))
(defn ease-out-sine   [t] (Math/sin (/ (* t Math/PI) 2.0)))
(defn ease-in-out-sine [t] (/ (- 1.0 (Math/cos (* t Math/PI))) 2.0))
(defn ease-in-expo    [t] (if (zero? t) 0.0 (Math/pow 2.0 (* 10.0 (- t 1.0)))))
(defn ease-out-expo   [t] (if (= t 1.0) 1.0 (- 1.0 (Math/pow 2.0 (* -10.0 t)))))
(defn ease-out-back
  [t]
  (let [c1 1.70158
        c3 (inc c1)
        u (- t 1.0)]
    (+ 1.0 (* c3 u u u) (* c1 u u))))
(defn ease-in-back
  "Robert Penner ease-in-back, the inverse of ease-out-back."
  [t]
  (let [c1 1.70158]
    (* t t (- (* (+ c1 1.0) t) c1))))
(defn ease-out-elastic
  [t]
  (cond
    (zero? t) 0.0
    (= t 1.0) 1.0
    :else (let [c4 (/ (* 2.0 Math/PI) 3.0)]
            (+ (* (Math/pow 2.0 (* -10.0 t)) (Math/sin (/ (- (* t 10.0) 0.75) c4))) 1.0))))
(defn ease-out-bounce
  [t]
  (let [n1 7.5625
        d1 2.75]
    (cond
      (< t (/ 1.0 d1)) (* n1 t t)
      (< t (/ 2.0 d1)) (let [u (- t (/ 1.5 d1))] (+ (* n1 u u) 0.75))
      (< t (/ 2.5 d1)) (let [u (- t (/ 2.25 d1))] (+ (* n1 u u) 0.9375))
      :else            (let [u (- t (/ 2.625 d1))] (+ (* n1 u u) 0.984375)))))

(def easings
  "keyword -> (t -> eased t). These are the curves used by the easings scenes."
  {:linear identity
   :in-quad ease-in-quad :out-quad ease-out-quad :in-out-quad ease-in-out-quad
   :in-cubic ease-in-cubic :out-cubic ease-out-cubic
   :in-sine ease-in-sine :out-sine ease-out-sine :in-out-sine ease-in-out-sine
   :in-expo ease-in-expo :out-expo ease-out-expo
   :in-back ease-in-back :out-back ease-out-back
   :out-elastic ease-out-elastic :out-bounce ease-out-bounce})

(defn easing
  "Look up a curve by keyword; unknown names fall back to linear."
  [k]
  (get easings k identity))

;; ---------------------------------------------------------------------------
;; Colour
;; ---------------------------------------------------------------------------

(defn unpack
  "Packed raylib Color (uint32) -> [r g b a] ints."
  [color]
  (let [c (bit-and (long color) 0xffffffff)]
    [(bit-and c 0xff)
     (bit-and (unsigned-bit-shift-right c 8) 0xff)
     (bit-and (unsigned-bit-shift-right c 16) 0xff)
     (bit-and (unsigned-bit-shift-right c 24) 0xff)]))

(defn pack
  "[r g b a] ints -> packed Color, clamping each channel."
  [[r g b a]]
  (rl/rgba (clamp r 0 255) (clamp g 0 255) (clamp b 0 255) (clamp a 0 255)))

(defn hsl->rgba
  "HSL with h in degrees and s/l/a in [0,1] -> packed raylib Color."
  [h s l & [a]]
  (let [h' (mod (double h) 360.0)
        c (* (- 1.0 (Math/abs (- (* 2.0 l) 1.0))) (double s))
        x (* c (- 1.0 (Math/abs (- (mod (/ h' 60.0) 2.0) 1.0))))
        m (- (double l) (/ c 2.0))
        [r g b] (condp >= h'
                  60.0  [c x 0.0]
                  120.0 [x c 0.0]
                  180.0 [0.0 c x]
                  240.0 [0.0 x c]
                  300.0 [x 0.0 c]
                  [c 0.0 x])]
    (rl/rgba (int (* 255.0 (+ r m)))
             (int (* 255.0 (+ g m)))
             (int (* 255.0 (+ b m)))
             (int (* 255.0 (double (or a 1.0)))))))

(defn rainbow
  "Hue cycling with time; `t` in seconds, one full turn per `period`."
  [t period]
  (hsl->rgba (* 360.0 (fract (/ (double t) (double period)))) 0.85 0.6 1.0))

(defn mix
  "Linear blend of two packed colours."
  [c1 c2 t]
  (let [[r1 g1 b1 a1] (unpack c1)
        [r2 g2 b2 a2] (unpack c2)]
    (pack [(lerp r1 r2 t) (lerp g1 g2 t) (lerp b1 b2 t) (lerp a1 a2 t)])))

(defn with-alpha
  "Replace the alpha channel of a packed colour."
  [color a]
  (let [[r g b _] (unpack color)]
    (pack [r g b (int (* 255.0 (double a)))])))

;; ---------------------------------------------------------------------------
;; 2D vectors and deterministic noise
;; ---------------------------------------------------------------------------

(defn v+ [[ax ay] [bx by]] [(+ (double ax) (double bx)) (+ (double ay) (double by))])
(defn v- [[ax ay] [bx by]] [(- (double ax) (double bx)) (- (double ay) (double by))])
(defn v* [[x y] k] [(* (double x) (double k)) (* (double y) (double k))])
(defn length [[x y]] (Math/sqrt (+ (* x x) (* y y))))
(defn normalize
  [[x y]]
  (let [l (length [x y])]
    (if (zero? l) [0.0 0.0] [(/ x l) (/ y l)])))
(defn rot2
  "Rotate [x y] by degrees."
  [[x y] angle]
  (let [r (deg->rad angle) c (Math/cos r) s (Math/sin r)]
    [(- (* x c) (* y s)) (+ (* x s) (* y c))]))
(defn polar
  "Point at radius `r`, degrees `angle`, from [cx cy]."
  [[cx cy] angle r]
  (let [[dx dy] (rot2 [r 0.0] angle)]
    [(+ cx dx) (+ cy dy)]))

(defn hash2
  "Pure pseudo-random in [0,1) from two numbers - no global RNG, so scenes are
   deterministic and a paused REPL can recompute the same value."
  [x y]
  (fract (* 43758.5453123
            (Math/sin (+ (* 127.1 (double x)) (* 311.7 (double y)))))))

(defn value-noise
  "Smooth 2D value noise in [0,1]. `scale` controls the cell size."
  [x y scale]
  (let [sx (/ (double x) (double scale))
        sy (/ (double y) (double scale))
        ix (int (Math/floor sx)) iy (int (Math/floor sy))
        fx (- sx ix) fy (- sy iy)
        u (smoothstep 0.0 1.0 fx) v (smoothstep 0.0 1.0 fy)
        a (hash2 ix iy) b (hash2 (inc ix) iy)
        c (hash2 ix (inc iy)) d (hash2 (inc ix) (inc iy))]
    (lerp (lerp a b u) (lerp c d u) v)))

;; ---------------------------------------------------------------------------
;; Particles (shapes_simple_particles, starfield, fireworks, flow field)
;; ---------------------------------------------------------------------------

(defn spawn-particle
  "Pure: one particle with position, velocity, life and colour."
  [x y vx vy life color]
  {:x (double x) :y (double y) :vx (double vx) :vy (double vy)
   :life (double life) :max-life (double life) :color color})

(defn step-particles
  "Pure: advance a vector of particles by dt, applying gravity and optional
   bounce against [width height]. Dead particles are dropped."
  [particles dt gravity bounds drag]
  (let [[w h] (or bounds [0.0 0.0])
        g (double gravity)
        d (double (or drag 0.0))]
    (vec
     (for [{:keys [x y vx vy life color max-life]} particles
           :when (pos? (- life (double dt)))]
       (let [damp (max 0.0 (- 1.0 (* d (double dt))))
             nvx (* vx damp)
             nvy (+ (* vy damp) (* g (double dt)))
             nx (+ x (* nvx (double dt)))
             ny (+ y (* nvy (double dt)))
             [fx fy nvx' nvy'] (if (and (pos? w) (or (< nx 0.0) (> nx w)))
                                 [(clamp nx 0.0 w) ny (- nvx) nvy]
                                 [nx ny nvx nvy])
             [fx2 fy2 nvx'' nvy''] (if (and (pos? h) (or (< fy 0.0) (> fy h)))
                                     [fx (clamp fy 0.0 h) nvx' (- nvy')]
                                     [fx fy nvx' nvy'])]
         {:x fx2 :y fy2 :vx nvx'' :vy nvy''
          :life (- life (double dt)) :max-life max-life :color color})))))

(defn particle-alpha
  "Fade a particle out over its lifetime; returns a packed colour."
  [{:keys [life max-life color]}]
  (with-alpha color (clamp (/ life max-life) 0.0 1.0)))
