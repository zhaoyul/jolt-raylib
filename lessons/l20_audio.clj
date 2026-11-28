(ns l20-audio
  "Lesson 20: audio showcase.

     jolt -m l20-audio
     (require 'l20-audio) (l20-audio/start!) (l20-audio/stop!)

   Nine scenes cover the raudio demos with generated assets only: loading and
   playing sounds, volume/pitch/pan, overlapping sounds, a real ADSR stream,
   positioning, raw stream callbacks, transport, a real mixed processor and a
   real FFT visualiser. Every sound is generated as PCM in Clojure; :setup owns
   the audio device, streams and callback arena; :teardown releases them.

   Sound events are played once, from :update only. Pausing freezes :update,
   so a sound never repeats while you edit state in the nREPL. The mixed
   callback is global: every scene resets its exponent to 1.0 before doing
   anything else, so leaving the distortion scene restores the clean mix."
  (:require [jolt.ffi :as ffi]
            [lesson.math :as m]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            [lesson.sfx :as sfx]
            [lesson.spectrum :as spectrum]
            [raylib.ffi :as rl]))

(def sample-rate 44100)
(def two-pi 6.283185307179586)
(def fft-size 1024)
(def spectrum-bins 512)
(def display-bins 24)
(def history-size 400)

(defonce audio-resources (atom nil))
(defonce stream-mode (atom :sine))
(defonce stream-phase (atom 0.0))
(defonce adsr
  (atom {:state :idle :value 0.0
         :attack 1.0 :decay 1.0 :sustain 0.5 :release 1.0}))
(defonce mix-exponent (atom 1.0))
(defonce mix-history (atom (vec (repeat history-size 0.0))))
(defonce spectrum-samples (atom (vec (repeat fft-size 0.0))))
(defonce spectrum-prev (atom (vec (repeat spectrum-bins 0.0))))
(defonce spectrum-bars (atom (vec (repeat display-bins 0.0))))

(declare stream-callback! mixed-callback!)

(def tones
  {:blip [660.0 0.12 :up]
   :bass [180.0 0.35 :flat]
   :noise [440.0 0.18 :square]
   :sweep [300.0 0.5 :down]
   :tick [880.0 0.05 :flat]
   ;; raylib 6 removed PlaySoundMulti: four independent Sounds can overlap.
   :multi-a [440.0 0.30 :flat]
   :multi-b [554.0 0.30 :flat]
   :multi-c [659.0 0.30 :flat]
   :multi-d [880.0 0.30 :flat]})

(defn- reset-shared-audio!
  "Global knobs belong to the device, not to a scene. Restore the neutral
   values at the start of every scene update."
  []
  (reset! stream-mode :sine)
  (reset! mix-exponent 1.0))

(defn- setup-stream!
  [base]
  (if-not (:ready? base)
    (do (reset! audio-resources base) base)
    (let [arena (ffi/shared-arena)
          cb (ffi/callback arena stream-callback!
                           [:pointer :uint] :void :collect-safe)
          mix-cb (ffi/callback arena mixed-callback!
                               [:pointer :uint] :void :collect-safe)
          stream (ffi/alloc rl/audio-stream-layout)]
      ;; Forward declarations are satisfied by the defns below at load time.
      (rl/load-audio-stream stream sample-rate 32 2)
      (rl/set-audio-stream-callback stream cb)
      (rl/play-audio-stream stream)
      ;; raylib stores this pointer globally, so keep the callback (and its
      ;; arena) alive until teardown detaches it.
      (rl/attach-audio-mixed-processor mix-cb)
      (let [r (assoc base :stream stream :arena arena
                           :callback cb :mixed-callback mix-cb)]
        (reset! audio-resources r)
        r))))

(defn setup!
  []
  (setup-stream! (sfx/setup! tones)))

(defn teardown!
  [_]
  (when-let [{:keys [ready? stream arena mixed-callback]} @audio-resources]
    (when ready?
      ;; Detach the same pointer we attached; a fresh callback pointer would
      ;; silently fail to remove raylib's globally stored processor.
      (when mixed-callback
        (try (rl/detach-audio-mixed-processor mixed-callback)
             (catch Throwable _ nil)))
      (when stream
        (try (rl/stop-audio-stream stream) (catch Throwable _ nil))
        (try (rl/unload-audio-stream stream) (catch Throwable _ nil))
        (try (ffi/free stream) (catch Throwable _ nil)))
      (when arena (try (ffi/close-arena arena) (catch Throwable _ nil)))))
  (sfx/teardown! nil)
  (reset! audio-resources nil)
  (reset! stream-mode :sine)
  (reset! mix-exponent 1.0)
  :released)

(defn- sound
  [key]
  (get-in @audio-resources [:sounds key]))

(defn- audio-on?
  []
  (boolean (:ready? @audio-resources)))

(defn step-adsr
  "Pure: one audio-sample step of the C example's ADSR state machine. `dt` is
  1/sample-rate. Sustain is a *level*, so release drains from it (as in
  UpdateEnvelope in audio_amp_envelope.c)."
  [env dt]
  (let [state (:state env)
        value (double (:value env))
        seconds (fn [key]
                  (max 0.1 (double (get env key 1.0))))]
    (case state
      :attack
      (let [v (+ value (/ (double dt) (seconds :attack)))]
        (if (>= v 1.0)
          (assoc env :value 1.0 :state :decay)
          (assoc env :value v)))
      :decay
      (let [sustain (double (:sustain env))
            v (- value (* (/ (- 1.0 sustain) (seconds :decay)) (double dt)))]
        (if (<= v sustain)
          (assoc env :value sustain :state :sustain)
          (assoc env :value v)))
      :sustain env
      :release
      (let [v (- value (* (/ (double (:sustain env)) (seconds :release))
                          (double dt)))]
        (if (<= v 0.001)
          (assoc env :value 0.0 :state :idle)
          (assoc env :value v)))
      env)))

(defn stream-callback!
  "raylib calls this on its audio thread. `buf` holds `frames` stereo float
   pairs; `stream-mode` is a plain atom knob editable from the nREPL. In
   :adsr mode each frame advances the envelope by one sample step."
  [buf frames]
  (let [n (* (int frames) 2)
        arr (float-array n)
        base @stream-phase
        mode @stream-mode]
    (if (= mode :adsr)
      (let [dt (/ 1.0 (double sample-rate))
            next-env (loop [i 0 env @adsr]
                       (if (>= i (int frames))
                         env
                         (let [env (step-adsr env dt)
                               p (+ base i)
                               v (float (* 0.12 (:value env)
                                            (Math/sin (* two-pi 440.0
                                                          (/ (double p) sample-rate)))))
                               off (* i 2)]
                           (aset-float arr off v)
                           (aset-float arr (inc off) v)
                           (recur (inc i) env))))]
        (reset! adsr next-env))
      (dotimes [i (int frames)]
        (let [p (+ base i)
              s (case mode
                  :square (if (neg? (Math/sin (* two-pi 220.0 (/ (double p) sample-rate)))) -1.0 1.0)
                  :mix (+ 0.6 (Math/sin (* two-pi 330.0 (/ (double p) sample-rate)))
                         0.4 (Math/sin (* two-pi 110.0 (/ (double p) sample-rate))))
                  0.0)
              v (float (* 0.06 (if (= mode :sine)
                                 (Math/sin (* two-pi 440.0 (/ (double p) sample-rate)))
                                 s)))
              off (* i 2)]
          (aset-float arr off v)
          (aset-float arr (inc off) v))))
    (ffi/write-array buf :float arr)
    (reset! stream-phase (+ base (int frames)))))

(defn distort-sample
  "Pure: sign-preserving power from audio_mixed_processor.c."
  [x exponent]
  (let [y (Math/pow (Math/abs (double x)) (double exponent))]
    (if (neg? x) (- y) y)))

(defn mixed-callback!
  "The global processor raylib calls on its audio thread with the final stereo
   mix (32-bit float pairs). We distort in place, keep an average-volume
   history, and capture a mono downmix for the FFT scene. No raylib calls and
   no printing here: raudio holds its device lock while this runs."
  [buf frames]
  (let [frames (int frames)]
    (when (pos? frames)
      (let [n (* frames 2)
            arr (ffi/read-array buf :float n)
            exponent @mix-exponent
            divisor (double frames)
            [average mono] (loop [i 0 avg 0.0 last-mono 0.0]
                             (if (>= i n)
                               [avg last-mono]
                               (let [left (double (aget arr i))
                                     right (double (aget arr (inc i)))
                                     l (distort-sample left exponent)
                                     r (distort-sample right exponent)]
                                 (aset-float arr i (float l))
                                 (aset-float arr (inc i) (float r))
                                 (recur (+ i 2)
                                        (+ avg (/ (Math/abs l) divisor)
                                           (/ (Math/abs r) divisor))
                                        (* 0.5 (+ l r))))))]
        (ffi/write-array buf :float arr)
        (swap! mix-history (fn [h] (conj (subvec h 1) average)))
        (swap! spectrum-samples (fn [s] (conj (subvec s 1) mono)))))))

(defn- audio-status
  [label]
  (rl/draw-text (str label "   audio: " (if (audio-on?) "ON" "OFF (no device)"))
                20 45 18 (if (audio-on?) rl/DARKGRAY rl/RED)))

(defn- press-space?
  []
  (rl/is-key-pressed rl/KEY-SPACE))

(defn update-loading
  [state _]
  (reset-shared-audio!)
  (when (and (press-space?) (audio-on?))
    (when-let [s (sound :blip)] (rl/play-sound s)))
  state)

(defn draw-loading!
  [{:keys [t]}]
  (audio-status "LoadSoundFromWave + PlaySound")
  (rl/draw-text "SPACE: one-shot blip (generated 16-bit PCM)" 20 85 20 rl/BLUE)
  (let [n 96]
    (dotimes [i n]
      (let [x (+ 40 i)
            env (Math/exp (* -8.0 (/ i n)))
            y (+ 260 (* 110.0 env (Math/sin (* two-pi 6.0 (/ i n)))))]
        (rl/draw-line (int x) (int y) (int x) 260 rl/ORANGE))))
  (rl/draw-text (str "wave phase " (float t)) 20 400 18 rl/GRAY))

(defn update-volume-pitch!
  [state _]
  (reset-shared-audio!)
  (let [p (:params state)
        volume (cond (rl/is-key-pressed rl/KEY-Q) (- (:volume p) 0.1)
                     (rl/is-key-pressed rl/KEY-E) (+ (:volume p) 0.1)
                     :else (:volume p))
        pitch (cond (rl/is-key-pressed rl/KEY-W) (- (:pitch p) 0.1)
                    (rl/is-key-pressed rl/KEY-R) (+ (:pitch p) 0.1)
                    :else (:pitch p))
        volume (m/clamp volume 0.0 1.0)
        pitch (m/clamp pitch 0.5 2.0)]
    (when-let [s (sound :bass)]
      (rl/set-sound-volume! s volume)
      (rl/set-sound-pitch! s pitch))
    (when (and (press-space?) (audio-on?))
      (when-let [s (sound :bass)] (rl/play-sound s)))
    (assoc state :params (assoc p :volume volume :pitch pitch))))

(defn draw-volume-pitch!
  [{:keys [params]}]
  (audio-status "SetSoundVolume / SetSoundPitch")
  (rl/draw-text "SPACE play   Q/E volume   W/R pitch" 20 85 20 rl/BLUE)
  (rl/draw-text (str "volume " (float (:volume params))
                     "   pitch " (float (:pitch params)))
                20 135 26 rl/ORANGE)
  (rl/draw-rectangle 40 230 (int (* 300 (:volume params))) 28 rl/GREEN)
  (rl/draw-rectangle-lines 40 230 300 28 rl/DARKGRAY)
  (rl/draw-text "float-coercion wrappers keep integer knobs out of :float args"
                20 300 16 rl/GRAY))

(def multi-keys [:multi-a :multi-b :multi-c :multi-d])

(defn update-multi
  [state _]
  (reset-shared-audio!)
  (let [p (:params state)
        played (int (:played p 0))
        triggered? (and (audio-on?) (press-space?))]
    (cond
      triggered?
      (when-let [s (sound (nth multi-keys (mod played (count multi-keys))))]
        (rl/play-sound s))
      (and (audio-on?) (rl/is-key-pressed rl/KEY-M))
      (doseq [key multi-keys]
        (when-let [s (sound key)] (rl/stop-sound s))))
    (let [playing? (boolean (some (fn [key]
                                    (when-let [s (sound key)]
                                      (rl/is-sound-playing s)))
                                  multi-keys))]
      (assoc state :params {:played (if triggered? (inc played) played)
                            :playing? playing?}))))

(defn draw-multi!
  [{:keys [params]}]
  (audio-status "overlapping sounds (raylib 6: no PlaySoundMulti)")
  (rl/draw-text "SPACE: play the next of 4 generated sounds   M: stop all"
                20 85 18 rl/BLUE)
  (rl/draw-text (str "sounds playing? " (boolean (:playing? params))
                     "   played " (:played params))
                20 140 24 rl/ORANGE)
  (dotimes [i 4]
    (rl/draw-circle (+ 120 (* i 140)) 300 30.0 (m/rainbow i 4.0))))

(defn envelope-level
  "Pure: ADSR shape at time `t` for the four knobs (seconds, 0..1)."
  [p t]
  (let [a (max 0.1 (double (:attack p)))
        d (max 0.1 (double (:decay p)))
        s (m/clamp (double (:sustain p)) 0.01 1.0)
        r (max 0.1 (double (:release p)))
        hold 0.4
        decay-end (+ a d)
        release-end (+ decay-end hold r)]
    (cond
      (< t a) (/ t a)
      (< t decay-end) (+ s (* (- 1.0 s) (/ (- decay-end t) d)))
      (< t (+ decay-end hold)) s
      (< t release-end) (* s (/ (- release-end t) r))
      :else 0.0)))

(defn- draw-envelope-graph!
  [p duration]
  (let [steps 400
        x0 40
        x1 440
        y0 340]
    (rl/draw-rectangle-lines x0 220 (- x1 x0) 130 rl/GRAY)
    (dotimes [i (dec steps)]
      (let [t1 (* duration (/ i steps))
            t2 (* duration (/ (inc i) steps))
            y1 (- y0 (* 100.0 (envelope-level p t1)))
            y2 (- y0 (* 100.0 (envelope-level p t2)))]
        (rl/draw-line (+ x0 i) (int y1) (+ x0 i 1) (int y2) rl/ORANGE)))))

(defn update-envelope!
  [state _]
  (reset-shared-audio!)
  (let [p (:params state)
        adjust (fn [key down up lo hi]
                 (m/clamp (cond (rl/is-key-pressed down) (- key 0.1)
                                (rl/is-key-pressed up) (+ key 0.1)
                                :else key)
                          lo hi))
        attack (adjust (:attack p) rl/KEY-Q rl/KEY-E 0.1 3.0)
        decay (adjust (:decay p) rl/KEY-W rl/KEY-R 0.1 3.0)
        sustain (adjust (:sustain p) rl/KEY-Z rl/KEY-X 0.01 1.0)
        release (adjust (:release p) rl/KEY-C rl/KEY-V 0.1 3.0)
        knobs {:attack attack :decay decay :sustain sustain :release release}
        env (merge @adsr knobs)
        env (if (press-space?) (assoc env :state :attack) env)
        env (if (rl/is-key-released rl/KEY-SPACE) (assoc env :state :release) env)]
    ;; The stream callback also steps this atom, so use reset! (one swap on
    ;; the audio thread cannot be lost by a second swap on the game thread).
    (reset! adsr env)
    (reset! stream-mode :adsr)
    (assoc state :params knobs)))

(defn draw-envelope!
  [{:keys [params]}]
  (audio-status "ADSR / real raw stream callback")
  (rl/draw-text "Hold SPACE: attack-decay-sustain   release: let go"
                20 85 18 rl/BLUE)
  (rl/draw-text (str "A " (float (:attack params))
                     "   D " (float (:decay params))
                     "   S " (float (:sustain params))
                     "   R " (float (:release params)))
                20 110 16 rl/GRAY)
  (let [duration (+ (:attack params) (:decay params) 0.4 (:release params))]
    (draw-envelope-graph! params duration))
  (let [env @adsr
        y (- 340 (* 100.0 (:value env)))]
    (rl/draw-circle 520 (int y) 5.0 rl/RED)
    (rl/draw-text (str (name (:state env)) " " (float (:value env)))
                  535 (int (- y 8)) 14 rl/RED))
  (rl/draw-text "Q/E A   W/R D   Z/X S   C/V R (edit params in nREPL too)"
                20 380 14 rl/GRAY))

(defn update-position
  [state _]
  (reset-shared-audio!)
  (let [p (:params state)
        pan (cond (rl/is-key-pressed rl/KEY-Q) (- (:pan p) 0.1)
                  (rl/is-key-pressed rl/KEY-E) (+ (:pan p) 0.1)
                  :else (:pan p))
        pan (m/clamp pan -1.0 1.0)]
    (when-let [s (sound :tick)]
      (rl/set-sound-pan! s pan)
      (when (press-space?) (rl/play-sound s)))
    (assoc state :params {:pan pan})))

(defn draw-position!
  [{:keys [params]}]
  (audio-status "SetSoundPan (stereo positioning)")
  (rl/draw-text "SPACE tick   Q/E pan left/right" 20 85 20 rl/BLUE)
  (let [x (+ 400 (* 300.0 (:pan params)))]
    (rl/draw-circle (int x) 260 40.0 rl/YELLOW)
    (rl/draw-line 80 260 720 260 rl/GRAY))
  (rl/draw-text (str "pan " (float (:pan params))) 20 370 24 rl/ORANGE))

(defn- mode-name
  [mode]
  (case mode :sine "SINE" :square "SQUARE" :mix "MIX" :adsr "ADSR" "?"))

(defn update-stream
  [state _]
  (reset-shared-audio!)
  (let [mode (cond (rl/is-key-pressed rl/KEY-Q) :sine
                   (rl/is-key-pressed rl/KEY-W) :square
                   (rl/is-key-pressed rl/KEY-E) :mix
                   :else @stream-mode)]
    (reset! stream-mode mode)
    state))

(defn draw-stream!
  [_]
  (audio-status "raw audio stream callback")
  (rl/draw-text "Q sine / W square / E mix (Clojure callback fills the buffer)"
                20 85 18 rl/BLUE)
  (rl/draw-text (str "mode " (mode-name @stream-mode)) 20 125 26 rl/ORANGE)
  (dotimes [i 180]
    (let [x (+ 40 i)
          v (case @stream-mode
              :square (if (pos? (Math/sin i)) 1.0 -1.0)
              :mix (+ 0.6 (Math/sin (* 0.2 i)) 0.4 (Math/sin (* 0.07 i)))
              (Math/sin (* 0.12 i)))
          y (+ 280 (* 90.0 v (Math/exp (* -1.0 (/ i 500.0)))))]
      (rl/draw-line (int x) (int y) (int x) 280 rl/GREEN))))

(defn update-transport
  [state _]
  (reset-shared-audio!)
  (when (audio-on?)
    (when-let [s (sound :sweep)]
      (cond
        (press-space?) (rl/play-sound s)
        (rl/is-key-pressed rl/KEY-B) (rl/pause-sound s)
        (rl/is-key-pressed rl/KEY-N) (rl/resume-sound s)
        (rl/is-key-pressed rl/KEY-M) (rl/stop-sound s))))
  (assoc state :params {:playing? (and (audio-on?)
                                       (rl/is-sound-playing (sound :sweep)))}))

(defn draw-transport!
  [{:keys [params]}]
  (audio-status "PauseSound / ResumeSound / StopSound")
  (rl/draw-text "SPACE play   B pause   N resume   M stop" 20 85 20 rl/BLUE)
  (rl/draw-text (str "playing? " (boolean (:playing? params))) 20 140 26 rl/ORANGE)
  (rl/draw-rectangle 120 220 560 120 rl/DARKGRAY)
  (rl/draw-text "P is reserved: it pauses the whole lesson via nREPL"
                150 265 20 rl/YELLOW))

(defn update-mixed!
  [state _]
  (reset-shared-audio!)
  (let [p (:params state)
        exponent (m/clamp (cond (rl/is-key-pressed rl/KEY-LEFT) (- (:exponent p) 0.05)
                                (rl/is-key-pressed rl/KEY-RIGHT) (+ (:exponent p) 0.05)
                                :else (:exponent p))
                          0.5 3.0)]
    (reset! mix-exponent exponent)
    (when (and (press-space?) (audio-on?))
      (when-let [s (sound :blip)] (rl/play-sound s)))
    (assoc state :params {:exponent exponent})))

(defn draw-mixed!
  [{:keys [params]}]
  (audio-status "AttachAudioMixedProcessor / DetachAudioMixedProcessor")
  (rl/draw-text "SPACE blip   LEFT/RIGHT distortion exponent   (global mix)"
                20 85 18 rl/BLUE)
  (rl/draw-text (str "exponent " (float (:exponent params))) 20 120 22 rl/ORANGE)
  (rl/draw-rectangle 199 199 402 34 rl/RAYWHITE)
  (let [history @mix-history]
    (dotimes [i history-size]
      (let [h (int (* 32.0 (nth history i)))]
        (rl/draw-line (+ 201 i) (- 232 h) (+ 201 i) 232 rl/RED))))
  (rl/draw-rectangle-lines 199 199 402 34 rl/GRAY)
  (rl/draw-text "the processor sees every sound in the final mix"
                200 255 16 rl/GRAY))

(defn update-visualizer!
  [state _]
  (reset-shared-audio!)
  (when (and (press-space?) (audio-on?))
    (when-let [s (sound :tick)] (rl/play-sound s)))
  ;; FFT runs on the game thread; the audio callback only captures samples.
  (let [magnitudes (spectrum/fft-magnitudes @spectrum-samples true)
        [prev bars] (spectrum/smooth-spectrum @spectrum-prev magnitudes)]
    (reset! spectrum-prev prev)
    (reset! spectrum-bars (vec (take display-bins bars))))
  state)

(defn draw-visualizer!
  [_]
  (audio-status "real FFT of the captured mixed output")
  (rl/draw-text "SPACE: trigger a tick   (Blackman window + FFT-1024 + dB)"
                20 85 18 rl/BLUE)
  (doseq [[i v] (map-indexed vector @spectrum-bars)]
    (let [h (int (* 240.0 v))]
      (rl/draw-rectangle (+ 30 (* i 32)) (- 390 h) 24 h (m/rainbow i display-bins))))
  (rl/draw-text (str spectrum-bins " bins computed, " display-bins " low bins shown")
                20 410 14 rl/GRAY))

(def scenes
  [{:name "load/play" :source "audio/audio_sound_loading"
    :params {} :update update-loading :draw draw-loading!}
   {:name "volume/pitch" :source "audio/audio_sound_loading"
    :params {:volume 0.8 :pitch 1.0}
    :update update-volume-pitch! :draw draw-volume-pitch!}
   {:name "multi" :source "audio/audio_sound_multi"
    :params {:played 0 :playing? false} :update update-multi :draw draw-multi!}
   {:name "envelope" :source "audio/audio_amp_envelope" :fidelity :full
    :params {:attack 1.0 :decay 1.0 :sustain 0.5 :release 1.0}
    :update update-envelope! :draw draw-envelope!}
   {:name "panning" :source "audio/audio_sound_positioning"
    :params {:pan 0.0} :update update-position :draw draw-position!}
   {:name "raw stream" :source "audio/audio_raw_stream"
    :params {} :update update-stream :draw draw-stream!}
   {:name "transport" :source "audio/audio_sound_loading"
    :params {:playing? false} :update update-transport :draw draw-transport!}
   {:name "mixed callback" :source "audio/audio_mixed_processor" :fidelity :full
    :params {:exponent 1.0} :update update-mixed! :draw draw-mixed!}
   {:name "visualizer" :source "audio/audio_spectrum_visualizer" :fidelity :full
    :params {} :update update-visualizer! :draw draw-visualizer!}])

(showcase/defshowcase :l20
  {:title "Jolt + raylib - L20 audio showcase"
   :background rl/RAYWHITE
   :setup setup!
   :teardown teardown!
   :footer "1-9: scene   [ ]: cycle   SPACE: trigger sound   P: pause (no replay)"})

(comment
  (start!)
  (stop!)
  (reset! stream-mode :mix)
  (showcase/params! assoc :attack 0.2 :decay 0.4 :sustain 0.3 :release 0.8)
  (rt/pause!)
  (showcase/params! assoc :pan -0.8)
  (rt/resume!))
