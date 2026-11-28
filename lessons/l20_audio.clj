(ns l20-audio
  "Lesson 20: audio showcase.

     jolt -m l20-audio
     (require 'l20-audio) (l20-audio/start!) (l20-audio/stop!)

   Nine scenes cover the raudio demos with generated assets only: loading and
   playing sounds, volume/pitch/pan, multi sounds, amplitude envelopes,
   positioning, raw stream callbacks, pause/resume/stop, a mixed processor and
   a visualiser. Every sound is generated as PCM in Clojure; :setup owns the
   audio device, streams and callback arena; :teardown releases them.

   Sound events are played once, from :update only. Pausing freezes :update,
   so a sound never repeats while you edit state in the nREPL."
  (:require [jolt.ffi :as ffi]
            [lesson.math :as m]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            [lesson.sfx :as sfx]
            [raylib.ffi :as rl]))

(def sample-rate 44100)
(def two-pi 6.283185307179586)
(defonce audio-resources (atom nil))
(defonce stream-mode (atom :sine))
(defonce stream-phase (atom 0.0))

(declare stream-callback!)

(def tones
  {:blip [660.0 0.12 :up]
   :bass [180.0 0.35 :flat]
   :noise [440.0 0.18 :square]
   :sweep [300.0 0.5 :down]
   :tick [880.0 0.05 :flat]})

(defn- setup-stream!
  [base]
  (if-not (:ready? base)
    (do (reset! audio-resources base) base)
    (let [arena (ffi/shared-arena)
          cb (ffi/callback arena stream-callback!
                           [:pointer :uint] :void :collect-safe)
          stream (ffi/alloc rl/audio-stream-layout)]
      ;; Forward declaration is satisfied by the defn below at load time.
      (rl/load-audio-stream stream sample-rate 32 2)
      (rl/set-audio-stream-callback stream cb)
      (rl/play-audio-stream stream)
      (let [r (assoc base :stream stream :arena arena :callback cb)]
        (reset! audio-resources r)
        r))))

(defn setup!
  []
  (setup-stream! (sfx/setup! tones)))

(defn teardown!
  [_]
  (when-let [{:keys [ready? stream arena]} @audio-resources]
    (when ready?
      (when stream
        (try (rl/stop-audio-stream stream) (catch Throwable _ nil))
        (try (rl/unload-audio-stream stream) (catch Throwable _ nil))
        (try (ffi/free stream) (catch Throwable _ nil)))
      (when arena (try (ffi/close-arena arena) (catch Throwable _ nil)))))
  (sfx/teardown! nil)
  (reset! audio-resources nil)
  :released)

(defn- sound
  [key]
  (get-in @audio-resources [:sounds key]))

(defn- audio-on?
  []
  (boolean (:ready? @audio-resources)))

(defn stream-callback!
  "raylib calls this on its audio thread. `buf` holds `frames` stereo float
   pairs; `stream-mode` is a plain atom knob editable from the nREPL."
  [buf frames]
  (let [n (* (int frames) 2)
        arr (float-array n)
        base @stream-phase
        mode @stream-mode]
    (dotimes [i (int frames)]
      (let [p (+ base i)
            s (case mode
                :square (if (neg? (Math/sin (* two-pi 220.0 (/ p sample-rate)))) -1.0 1.0)
                :mix (+ 0.6 (Math/sin (* two-pi 330.0 (/ p sample-rate)))
                       0.4 (Math/sin (* two-pi 110.0 (/ p sample-rate))))
                0.0)
            v (float (* 0.06 (if (= mode :sine)
                               (Math/sin (* two-pi 440.0 (/ p sample-rate)))
                               s)))
            off (* i 2)]
        (aset-float arr off v)
        (aset-float arr (inc off) v)))
    (ffi/write-array buf :float arr)
    (reset! stream-phase (+ base (int frames)))))

(defn- audio-status
  [label]
  (rl/draw-text (str label "   audio: " (if (audio-on?) "ON" "OFF (no device)"))
                20 45 18 (if (audio-on?) rl/DARKGRAY rl/RED)))

(defn- press-space?
  []
  (rl/is-key-pressed rl/KEY-SPACE))

(defn update-loading
  [state _]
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
      (rl/set-sound-volume s (float volume))
      (rl/set-sound-pitch s (float pitch)))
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
  (rl/draw-text "pitch changes playback speed without regenerating PCM"
                20 300 16 rl/GRAY))

(defn update-multi
  [state _]
  (when (audio-on?)
    (cond
      (press-space?) (dotimes [_ 4] (when-let [s (sound :blip)] (rl/play-sound-multi s)))
      (rl/is-key-pressed rl/KEY-M) (rl/stop-sound-multi)))
  (assoc state :params {:playing? (and (audio-on?) (rl/is-sound-playing (sound :blip)))}))

(defn draw-multi!
  [{:keys [params]}]
  (audio-status "PlaySoundMulti / StopSoundMulti")
  (rl/draw-text "SPACE: overlap 4 sounds   M: stop all" 20 85 20 rl/BLUE)
  (rl/draw-text (str "multi playing? " (boolean (:playing? params)))
                20 140 26 rl/ORANGE)
  (dotimes [i 6]
    (rl/draw-circle (+ 90 (* i 100)) 300 30.0 (m/rainbow i 6.0))))

(defn- envelope
  "Pure: exponential decay from 1 to near zero over `t` seconds."
  [t seconds]
  (Math/exp (* (- seconds) t)))

(defn draw-envelope!
  [_]
  (audio-status "amplitude envelope")
  (rl/draw-text "SPACE: pluck with an exponential decay" 20 85 20 rl/BLUE)
  (dotimes [i 240]
    (let [x (+ 40 i)
          y (- 330 (* 200.0 (envelope (/ i 240.0) 5.0)))]
      (rl/draw-line (int x) (int y) (int (inc x)) (int y) rl/ORANGE)))
  (rl/draw-text "envelope(t) = exp(-5t)" 40 370 18 rl/GRAY))

(defn update-position
  [state _]
  (let [p (:params state)
        pan (cond (rl/is-key-pressed rl/KEY-Q) (- (:pan p) 0.1)
                  (rl/is-key-pressed rl/KEY-E) (+ (:pan p) 0.1)
                  :else (:pan p))
        pan (m/clamp pan -1.0 1.0)]
    (when-let [s (sound :tick)]
      (rl/set-sound-pan s (float pan))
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
  (case mode :sine "SINE" :square "SQUARE" :mix "MIX" "?"))

(defn update-stream
  [state _]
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

(defn- spectrum-bars
  "Pure: deterministic spectrum-like bars driven by time and an impulse."
  [t impulse]
  (mapv (fn [i]
          (let [base (+ 0.15 (* 0.85 (Math/abs
                                     (Math/sin (+ (* 0.5 i) (* t 1.7))))))
                tail (* impulse (Math/exp (* -0.35 i)))]
            (m/clamp (+ base tail) 0.0 1.0)))
        (range 24)))

(defn update-visualizer!
  [state _]
  (let [impulse (if (and (press-space?) (audio-on?))
                  (do (when-let [s (sound :tick)] (rl/play-sound s)) 1.0)
                  (max 0.0 (- (:impulse (:params state) 0.0) 0.05)))]
    (assoc state :params {:impulse impulse})))

(defn draw-visualizer!
  [{:keys [t params]}]
  (audio-status "spectrum visualiser (pure bars + one-shot tick)")
  (rl/draw-text "SPACE: trigger a peak" 20 85 20 rl/BLUE)
  (doseq [[i v] (map-indexed vector (spectrum-bars t (:impulse params)))]
    (let [h (int (* 240.0 v))]
      (rl/draw-rectangle (+ 30 (* i 32)) (- 390 h) 24 h (m/rainbow i 24.0)))))

(def scenes
  [{:name "load/play" :source "audio/audio_sound_loading"
    :params {} :update update-loading :draw draw-loading!}
   {:name "volume/pitch" :source "audio/audio_sound_loading"
    :params {:volume 0.8 :pitch 1.0}
    :update update-volume-pitch! :draw draw-volume-pitch!}
   {:name "multi" :source "audio/audio_sound_multi"
    :params {:playing? false} :update update-multi :draw draw-multi!}
   {:name "envelope" :source "audio/audio_amp_envelope"
    :params {} :draw draw-envelope!}
   {:name "panning" :source "audio/audio_sound_positioning"
    :params {:pan 0.0} :update update-position :draw draw-position!}
   {:name "raw stream" :source "audio/audio_raw_stream"
    :params {} :update update-stream :draw draw-stream!}
   {:name "transport" :source "audio/audio_sound_loading"
    :params {:playing? false} :update update-transport :draw draw-transport!}
   {:name "mixed callback" :source "audio/audio_mixed_processor"
    :params {} :update update-stream :draw draw-stream!}
   {:name "visualizer" :source "audio/audio_spectrum_visualizer"
    :params {:impulse 0.0} :update update-visualizer! :draw draw-visualizer!}])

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
  (rt/pause!)
  (showcase/params! assoc :pan -0.8)
  (rt/resume!))
