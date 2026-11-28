(ns lesson.sfx
  "Generated sound effects shared by the games. The pure `tone-samples` can be
   tested in the REPL; the `!` functions own the device and every Sound pointer."
  (:require [jolt.ffi :as ffi]
            [raylib.ffi :as rl]))

(def sample-rate 44100)
(def two-pi 6.283185307179586)

(defonce resources (atom nil))

(defn tone-samples
  "16-bit mono PCM for a beep. `kind`: :up sweep, :down sweep, :flat sine,
   :square square wave. Pure, so tests can inspect the waveform."
  [freq seconds kind]
  (let [n (int (* sample-rate seconds))
        arr (short-array n)]
    (dotimes [i n]
      (let [t (/ i (double sample-rate))
            f (case kind
                :up   (+ freq (* 900.0 t))
                :down (max 60.0 (- (+ freq 300.0) (* 900.0 t)))
                freq)
            wave (case kind
                   :square (if (neg? (Math/sin (* two-pi f t))) -1.0 1.0)
                   (Math/sin (* two-pi f t)))
            env (Math/exp (* -12.0 t))
            v (* 0.35 env wave)]
        (aset-short arr i (short (* 30000.0 v)))))
    arr))

(defn load-sound!
  "Upload PCM to VRAM-adjacent audio memory and return our own Sound storage."
  [samples]
  (let [n (alength samples)]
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
          ;; Aggregate return: destination pointer is Jolt's first argument.
          (rl/load-sound-from-wave sound wave)
          sound)))))

(defn setup!
  "`tones` maps a key to [freq seconds kind]. Returns a descriptor for teardown."
  [tones]
  (rl/init-audio-device)
  (if-not (rl/is-audio-device-ready)
    (reset! resources {:ready? false :sounds {}})
    (let [sounds (into {} (map (fn [[k [freq secs kind]]]
                                 [k (load-sound! (tone-samples freq secs kind))])
                               tones))]
      (reset! resources {:ready? true :sounds sounds})))
  @resources)

(defn teardown!
  [_]
  (when-let [{:keys [ready? sounds]} @resources]
    (when ready?
      (doseq [s (vals sounds)]
        (rl/unload-sound s)
        (ffi/free s)))
    (rl/close-audio-device))
  (reset! resources nil)
  :released)

(defn play!
  [key]
  (when-let [s (get-in @resources [:sounds key])]
    (rl/play-sound s)))
