(ns l06-sound
  "Lesson 6: sound effects, a C callback, and a small complete game.

    jolt -m l06-sound

    (require 'l06-sound)
    (l06-sound/start!)     ; future returns immediately
    (l06-sound/stop!)

  Catch falling gems with the paddle. Catching and missing play generated
  sounds; a Clojure callback writes looping music on raylib's audio thread.
  The runtime's :setup / :teardown hooks own every audio resource.

  Homework: M mutes the callback; consecutive catches raise pitch;
  inject an rng sequence into `spawn-gem` like L08 and unit-test it."
  (:require [jolt.ffi :as ffi]
            [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def window-width 800)
(def window-height 450)
(def paddle-w 80)
(def paddle-h 14)
(def paddle-y 360)
(def gem-r 12)
(def move-speed 320.0)
(def sample-rate 44100)
(def two-pi 6.283185307179586)

(def initial-state
  {:x 360.0
   :gem-x 400.0
   :gem-y (- gem-r)
   :gem-speed 180.0
   :score 0
   :misses 0
   :event nil})

(defn clamp
  [v lo hi]
  (max lo (min hi v)))

(defn colliding?
  "Pure AABB test: falling gem against the paddle."
  [px gem-x gem-y]
  (and (> (+ gem-x gem-r) px)
       (< (- gem-x gem-r) (+ px paddle-w))
       (> (+ gem-y gem-r) paddle-y)
       (< (- gem-y gem-r) (+ paddle-y paddle-h))))

(defn spawn-gem
  "Put the next gem above the window at a random x and speed."
  [s]
  (assoc s :gem-x (+ gem-r (rand (- window-width (* 2 gem-r))))
         :gem-y (- gem-r)
         :gem-speed (+ 150.0 (rand 130.0))))

(defn step
  "Pure one-step logic. `dir` is -1/0/1 and `reset?` is a bool, so this is
   easy to call from the REPL without a window."
  [s dt dir reset?]
  (if reset?
    (spawn-gem initial-state)
    (let [x (clamp (+ (:x s) (* move-speed dir dt))
                   0.0 (- window-width paddle-w))
          gy (+ (:gem-y s) (* (:gem-speed s) dt))]
      (cond
        (colliding? x (:gem-x s) gy)
        (-> s (assoc :x x :event :catch) (update :score inc) (spawn-gem))

        (> gy (+ window-height gem-r))
        (-> s (assoc :x x :event :miss) (update :misses inc) (spawn-gem))

        :else
        (assoc s :x x :gem-y gy :event nil)))))

;; ---------------------------------------------------------------------------
;; Generated sounds and music
;; ---------------------------------------------------------------------------

(defonce audio (atom nil))
(defonce music-phase (atom 0.0))

(defn tone-samples
  "16-bit mono PCM for a sound effect. :up sweeps upward, :down falls."
  [kind]
  (let [n (if (= kind :up) 5292 8820)
        arr (short-array n)]
    (dotimes [i n]
      (let [t (/ i (double sample-rate))
            freq (if (= kind :up)
                   (+ 440.0 (* 900.0 t))
                   (- 300.0 (* 700.0 t)))
            env (Math/exp (* -14.0 t))
            v (* 0.5 env (Math/sin (* two-pi freq t)))]
        (aset-short arr i (short (* 30000.0 v)))))
    arr))

(defn load-tone!
  "Upload a generated Wave as a Sound. The returned struct is copied into our
   own 32-byte storage, which stays alive until teardown."
  [kind]
  (let [samples (tone-samples kind)
        n (alength samples)]
    (with-open [arena (ffi/confined-arena)]
      (let [wave (ffi/alloc arena rl/wave-layout)
            data (ffi/alloc arena (* 2 n))]
        (ffi/write-field wave rl/wave-layout :frame-count n)
        (ffi/write-field wave rl/wave-layout :sample-rate sample-rate)
        (ffi/write-field wave rl/wave-layout :sample-size 16)
        (ffi/write-field wave rl/wave-layout :channels 1)
        (ffi/write-array data :int16 samples)
        (ffi/write-field wave rl/wave-layout :data data)
        (let [sound (ffi/alloc rl/sound-layout)]
          ;; Aggregate return: `sound` is the destination pointer, first arg.
          (rl/load-sound-from-wave sound wave)
          sound)))))

(defn music-callback!
  "Called by raylib on the audio thread. `buf` holds `frames` stereo float
   pairs; fill it with a four-note arpeggio. :collect-safe in setup! activates
   that thread before this fn runs."
  [buf frames]
  (let [n (* frames 2)
        arr (float-array n)
        base @music-phase]
    (dotimes [i frames]
      (let [p (+ base i)
            idx (mod (quot (long p) 6615) 4)
            freq (nth [261.63 329.63 392.0 523.25] idx)
            v (float (* 0.05 (Math/sin (* two-pi freq (/ p (double sample-rate))))))
            off (* i 2)]
        (aset-float arr off v)
        (aset-float arr (inc off) v)))
    (reset! music-phase (+ base frames))
    (ffi/write-array buf :float arr)))

(defn setup-audio!
  []
  (rl/init-audio-device)
  (if-not (rl/is-audio-device-ready)
    (reset! audio {:enabled false})
    (let [arena (ffi/shared-arena)
          cb (ffi/callback arena music-callback!
                           [:pointer :uint] :void :collect-safe)
          blip (load-tone! :up)
          buzz (load-tone! :down)
          stream (ffi/alloc rl/audio-stream-layout)]
      (rl/load-audio-stream stream sample-rate 32 2)
      (rl/set-audio-stream-callback stream cb)
      (rl/play-audio-stream stream)
      (reset! audio {:enabled true :blip blip :buzz buzz
                     :stream stream :arena arena})))
  @audio)

(defn teardown-audio!
  [_]
  (when-let [{:keys [enabled blip buzz stream arena]} @audio]
    (when enabled
      ;; Stop the stream before releasing the callback C might still call.
      (rl/stop-audio-stream stream)
      (rl/unload-audio-stream stream)
      (rl/unload-sound blip)
      (rl/unload-sound buzz)
      (ffi/free stream)
      (ffi/free blip)
      (ffi/free buzz)
      (ffi/close-arena arena)
      (rl/close-audio-device)))
  (reset! audio nil)
  :released)

(defn update-state!
  [s dt]
  (let [dir (cond (or (rl/is-key-down rl/KEY-LEFT) (rl/is-key-down rl/KEY-A)) -1
                  (or (rl/is-key-down rl/KEY-RIGHT) (rl/is-key-down rl/KEY-D)) 1
                  :else 0)
        next-state (step s dt dir (rl/is-key-pressed rl/KEY-R))]
    (case (:event next-state)
      :catch (when-let [b (:blip @audio)] (rl/play-sound b))
      :miss  (when-let [b (:buzz @audio)] (rl/play-sound b))
      nil)
    ;; Sound events are one-shot; do not let the next frame replay them.
    (assoc next-state :event nil)))

(defn draw!
  [{:keys [x gem-x gem-y score misses]}]
  (rl/draw-rectangle (int x) paddle-y paddle-w paddle-h rl/BLUE)
  (rl/draw-circle (int gem-x) (int gem-y) (float gem-r) rl/YELLOW)
  (rl/draw-text (str "score: " score "    misses: " misses)
                20 20 20 rl/DARKGRAY)
  (rl/draw-text (str "audio: " (if (:enabled @audio) "on" "off"))
                20 48 20 rl/DARKGRAY))

(runtime/deflesson :l06
  {:title "Jolt + raylib - lesson 6"
   :initial-state initial-state
   :update update-state!
   :draw draw!
   :footer "LEFT/RIGHT: move    R: reset"
   :setup setup-audio!
   :teardown teardown-audio!})


(comment
  (start!)
  (stop!)
  )
