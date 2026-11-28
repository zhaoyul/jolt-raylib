(ns lesson.spectrum
  "Pure signal helpers for the L20 audio visualiser. No raylib, no atoms, no
   audio device: every function can be called from a paused nREPL.

   The transform is the same Cooley-Tukey / Blackman-window / dB-normalisation
   pipeline as vendor/raylib-6.0/examples/audio/audio_spectrum_visualizer.c,
   but it works on plain Clojure data so the steps are inspectable.")

(defn power-of-two?
  "True for 2, 4, 8, ... (not 1, which is too small for an FFT)."
  [n]
  (and (integer? n) (> (int n) 1) (zero? (bit-and (int n) (dec (int n))))))

(defn- bit-width
  [n]
  (loop [n (int n) bits 0]
    (if (<= n 1) bits (recur (quot n 2) (inc bits)))))

(defn- reverse-bits
  [i bits]
  (loop [i (int i) bits (int bits) result 0]
    (if (zero? bits)
      result
      (recur (bit-shift-right i 1)
             (dec bits)
             (bit-or (bit-shift-left result 1) (bit-and i 1))))))

(defn blackman-weight
  "Pure: raylib's Blackman window weight for bin `i` of `n` samples."
  [i n]
  (let [x (/ (* 2.0 Math/PI (double i)) (double (dec (int n))))]
    (+ 0.42 (* -0.5 (Math/cos x)) (* 0.08 (Math/cos (* 2.0 x))))))

(defn fft-magnitudes
  "Pure in/out FFT. `samples` is a sequence of N real numbers, N a power of
   two >= 2. With `window?` true, apply the Blackman window first. Returns N/2
   non-negative magnitudes divided by N, matching the C example's
   `sqrt(re*re + im*im)/FFT_WINDOW_SIZE`.

   Local double arrays keep the transform fast; nothing mutable escapes."
  [samples window?]
  (let [samples (vec samples)
        n (count samples)]
    (when-not (power-of-two? n)
      (throw (ex-info "FFT size must be a power of two >= 2" {:n n})))
    (let [re (double-array n)
          im (double-array n)]
      (dotimes [i n]
        (let [w (if window? (blackman-weight i n) 1.0)]
          (aset-double re i (* (double (nth samples i)) w))))
      ;; Bit-reversal permutation, in place.
      (let [bits (bit-width n)]
        (dotimes [i n]
          (let [j (reverse-bits i bits)]
            (when (< i j)
              (let [tmp (aget re i)]
                (aset-double re i (aget re j))
                (aset-double re j tmp))
              (let [tmp (aget im i)]
                (aset-double im i (aget im j))
                (aset-double im j tmp))))))
      ;; Cooley-Tukey butterflies: len = 2, 4, ... n.
      (loop [len 2]
        (when (<= len n)
          (let [half (quot len 2)
                angle (/ (* -2.0 Math/PI) (double len))
                unit-r (Math/cos angle)
                unit-i (Math/sin angle)]
            (loop [base 0]
              (when (< base n)
                (loop [j 0 tw-r 1.0 tw-i 0.0]
                  (when (< j half)
                    (let [even-index (+ base j)
                          odd-index (+ even-index half)
                          even-r (aget re even-index)
                          even-i (aget im even-index)
                          odd-r (aget re odd-index)
                          odd-i (aget im odd-index)
                          prod-r (- (* odd-r tw-r) (* odd-i tw-i))
                          prod-i (+ (* odd-r tw-i) (* odd-i tw-r))]
                      (aset-double re even-index (+ even-r prod-r))
                      (aset-double im even-index (+ even-i prod-i))
                      (aset-double re odd-index (- even-r prod-r))
                      (aset-double im odd-index (- even-i prod-i))
                      (let [next-r (- (* tw-r unit-r) (* tw-i unit-i))
                            next-i (+ (* tw-r unit-i) (* tw-i unit-r))]
                        (recur (inc j) next-r next-i)))))
                (recur (+ base len))))
            (recur (* len 2)))))
      (mapv (fn [i]
              (/ (Math/sqrt (+ (* (aget re i) (aget re i))
                               (* (aget im i) (aget im i))))
                 (double n)))
            (range (quot n 2))))))

(defn normalize-db
  "Pure: map one smoothed magnitude to a bar in [0, 1]. The C example uses
   -100 dB .. -30 dB, so -30 dB or louder is full scale."
  [magnitude]
  (let [db (* (/ 20.0 (Math/log 10.0))
              (Math/log (Math/max (Math/abs (double magnitude)) 1e-40)))
        normalized (/ (+ db 100.0) 70.0)]
    (max 0.0 (min 1.0 normalized))))

(defn smooth-spectrum
  "Pure: [next-previous bars] from previous and current magnitudes.
   Smoothing is 0.8*prev + 0.2*current, as in audio_spectrum_visualizer.c."
  [previous magnitudes]
  (when-not (= (count previous) (count magnitudes))
    (throw (ex-info "spectrum lengths differ"
                    {:previous (count previous) :magnitudes (count magnitudes)})))
  (let [next-previous (mapv (fn [p m] (+ (* 0.8 (double p)) (* 0.2 (double m))))
                            previous magnitudes)]
    [next-previous (mapv normalize-db next-previous)]))
