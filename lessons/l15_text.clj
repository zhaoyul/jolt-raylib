(ns l15-text
  "Lesson 15: text rendering showcase.

     jolt -m l15-text
     (require 'l15-text) (l15-text/start!) (l15-text/stop!)

   DrawText vs DrawTextEx vs DrawTextPro, an input box, wrapping and bounds,
   line spacing, a writing animation, coloured inline segments and font
   texture filters. The default Font is struct-by-value: one storage pointer
   is allocated in :setup and reused by every scene."
  (:require [clojure.string :as str]
            [jolt.ffi :as ffi]
            [lesson.draw :as draw]
            [lesson.math :as m]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            [raylib.ffi :as rl]))

(defonce default-font (atom nil))

(defn setup-font!
  []
  (let [p (ffi/alloc rl/font-layout)]
    ;; Aggregate return: our pointer is the first Jolt argument.
    (rl/get-font-default p)
    (reset! default-font p)
    p))

(defn teardown-font!
  [_]
  (when-let [p @default-font]
    (try (rl/set-text-line-spacing -1) (catch Throwable _ nil))
    (ffi/free p)
    (reset! default-font nil))
  :released)

(defn- measure-with-font!
  [font text size spacing]
  (ffi/with-layout [out rl/vector2-layout]
    ;; Destination pointer first, then the C arguments of MeasureTextEx.
    (rl/measure-text-ex out font text (float size) (float spacing))
    [(ffi/read-field out rl/vector2-layout :x)
     (ffi/read-field out rl/vector2-layout :y)]))

(defn draw-default-text!
  [{:keys [t]}]
  (let [text "raylib 6.0 on Jolt"
        size 32
        w (rl/measure-text text size)]
    (rl/draw-text "DrawText + MeasureText (default bitmap font)" 20 50 18 rl/DARKGRAY)
    (rl/draw-rectangle 100 110 (+ w 40) 56 rl/SKYBLUE)
    (rl/draw-text text (int (/ (- 800 w) 2)) 120 size rl/WHITE)
    (rl/draw-text (str "width=" w "  chars=" (count text)
                       "  phase=" (float t)) 20 200 20 rl/DARKGRAY)
    (rl/draw-text "ABCDEFGHIJKLMNOPQRSTUVWXYZ 0123456789" 20 250 22 rl/BLUE)
    (rl/draw-text "The quick brown fox jumps over the lazy dog." 20 290 20 rl/DARKGRAY)))

(defn draw-text-ex!
  [{:keys [t params]}]
  (when-let [font @default-font]
    (let [text "Sized with DrawTextEx"
          size (:size params)
          [w _] (measure-with-font! font text size 1.0)]
      (rl/draw-text "DrawTextEx: Font by value, size as C float" 20 50 18 rl/DARKGRAY)
      (draw/with-v2 [pos [60.0 150.0]]
            (rl/draw-text-ex font text pos (float size) (float 1.0) rl/BLUE))
      (rl/draw-text (str "measured " (int w) " px   Q/E resize") 20 230 20 rl/DARKGRAY)
      (rl/draw-text "in nREPL: (showcase/params! assoc :size 48.0)" 20 270 16 rl/GRAY)
      (rl/draw-circle (+ 80 (* 220.0 (m/fract t))) 350 10.0 rl/ORANGE))))

(defn update-ex
  [state _]
  (let [p (:params state)
        size (cond (rl/is-key-pressed rl/KEY-Q) (- (:size p) 4.0)
                   (rl/is-key-pressed rl/KEY-E) (+ (:size p) 4.0)
                   :else (:size p))]
    (assoc state :params (assoc p :size (m/clamp size 12.0 56.0)))))

(defn draw-text-pro!
  [{:keys [t]}]
  (when-let [font @default-font]
    (let [text "ROTATE + SCALE"
          angle (* 18.0 (Math/sin t))]
      (rl/draw-text "DrawTextPro: position, pivot, rotation, spacing" 20 50 18 rl/DARKGRAY)
      (draw/with-v2 [pos [210.0 220.0]]
        (draw/with-v2 [pivot [0.0 0.0]]
          (rl/draw-text-pro font text pos pivot (float angle)
                            (float 1.6) (float 2.0) rl/MAGENTA)))
      (rl/draw-circle 210 220 5.0 rl/RED)
      (rl/draw-text (str "angle " (float angle) " deg") 20 300 20 rl/DARKGRAY))))

(defn- append-char
  "Pure: append a printable codepoint, ignoring scene-selection digits."
  [buffer code]
  (if (and (<= 32 code 126) (not (<= 49 code 57)) (< (count buffer) 28))
    (str buffer (char code))
    buffer))

(defn update-input
  [state _]
  (let [buffer (:buffer (:params state))
        chars (loop [b buffer]
                (let [c (rl/get-char-pressed)]
                  (if (zero? c) b (recur (append-char b c)))))
        buffer (if (and (seq chars) (rl/is-key-pressed rl/KEY-BACKSPACE))
                 (subs chars 0 (dec (count chars)))
                 chars)]
    (assoc state :params {:buffer buffer})))

(defn draw-input!
  [{:keys [params t]}]
  (let [buffer (:buffer params)
        caret? (< (m/fract t) 0.5)]
    (rl/draw-text "text input box (digits 1-9 are reserved for scene switching)"
                  20 50 16 rl/DARKGRAY)
    (rl/draw-rectangle 60 140 680 72 rl/WHITE)
    (rl/draw-rectangle-lines 60 140 680 72 rl/GRAY)
    (rl/draw-text (str buffer (if caret? "|" "")) 80 160 30 rl/DARKGRAY)
    (rl/draw-text "GetCharPressed + IsKeyPressed(BACKSPACE)" 60 250 20 rl/BLUE)))

(defn- wrap-words
  "Pure: greedy word wrap by character count."
  [text width]
  (reduce (fn [lines word]
            (let [line (peek lines)]
              (if (or (nil? line) (> (+ (count line) 1 (count word)) width))
                (conj lines word)
                (conj (pop lines) (str line " " word)))))
          [] (str/split text #"\s+")))

(defn draw-bounds!
  [{:keys [t]}]
  (let [text "Wrap a long sentence into a measured rectangle, then draw its bounds."
        lines (wrap-words text 26)
        box-h (+ 20 (* (count lines) 28))
        h (min 260 box-h)]
    (rl/draw-text "MeasureTextEx + word wrapping" 20 50 18 rl/DARKGRAY)
    (rl/draw-rectangle 80 110 640 h rl/rgba 255 255 255 200)
    (rl/draw-rectangle-lines 80 110 640 h rl/BLUE)
    (doseq [[i line] (map-indexed vector lines)]
      (rl/draw-text line 100 (+ 125 (* i 28)) 22 rl/DARKGRAY))
    (rl/draw-text (str "lines=" (count lines) "  box=" h "px  t=" (float t))
                  80 (+ 130 h) 16 rl/GRAY)))

(defn update-spacing
  [state _]
  (let [p (:params state)
        spacing (cond (rl/is-key-pressed rl/KEY-Q) (- (:spacing p) 2)
                      (rl/is-key-pressed rl/KEY-E) (+ (:spacing p) 2)
                      :else (:spacing p))
        spacing (m/clamp spacing -2 16)]
    (rl/set-text-line-spacing (int spacing))
    (assoc state :params (assoc p :spacing spacing))))

(defn draw-spacing!
  [{:keys [params]}]
  (rl/draw-text "SetTextLineSpacing: Q / E" 20 50 18 rl/DARKGRAY)
  (rl/draw-text (str "spacing = " (:spacing params)) 20 85 22 rl/RED)
  (doseq [[i line] (map-indexed vector ["first line" "second line" "third line"])]
    (rl/draw-text line 80 (+ 150 (* i 42)) 26 rl/DARKGRAY)))

(defn draw-writing!
  [{:keys [t]}]
  (let [text "Interactive development is the point."
        n (min (count text) (int (* (m/fract (* t 0.35)) (inc (count text)))))]
    (rl/draw-text "writing animation: pure prefix of the string" 20 50 18 rl/DARKGRAY)
    (rl/draw-rectangle 60 120 680 70 rl/DARKGRAY)
    (rl/draw-text (subs text 0 n) 80 140 30 rl/YELLOW)
    (rl/draw-text (str "visible chars: " n "/" (count text)) 60 220 20 rl/BLUE)))

(defn- styled-segments
  "Pure: split a line into [text colour] segments."
  [words]
  (map-indexed (fn [i word] [word (nth [rl/RED rl/GREEN rl/BLUE rl/MAGENTA]
                                       (mod i 4))]) words))

(defn draw-inline-style!
  [{:keys [t]}]
  (rl/draw-text "inline styling: draw each segment with its own tint" 20 50 18 rl/DARKGRAY)
  (rl/draw-rectangle 60 130 680 70 rl/WHITE)
  (let [segments (styled-segments ["Jolt" "raylib" "FFI" "REPL"])
        texts (mapv first segments)
        colors (mapv second segments)]
    (loop [x 80, i 0]
      (when (< i (count texts))
        (let [word (nth texts i)
              color (nth colors i)
              w (rl/measure-text word 30)]
          (rl/draw-text word x 150 30 color)
          (recur (+ x w (rl/measure-text " " 30)) (inc i))))))
  (rl/draw-text "pause and change the palette in lesson.math/rainbow"
                20 240 18 (m/rainbow t 5.0)))

(defn- font-texture
  [font]
  {:id (ffi/read-field font rl/font-layout [:texture :id])
   :width (ffi/read-field font rl/font-layout [:texture :width])
   :height (ffi/read-field font rl/font-layout [:texture :height])
   :mipmaps (ffi/read-field font rl/font-layout [:texture :mipmaps])
   :format (ffi/read-field font rl/font-layout [:texture :format])})

(defn update-filter
  [state _]
  (let [p (:params state)
        filter (cond (rl/is-key-pressed rl/KEY-Q) rl/TEXTURE-FILTER-POINT
                     (rl/is-key-pressed rl/KEY-E) rl/TEXTURE-FILTER-LINEAR
                     :else (:filter p))]
    (when-let [font @default-font]
      (draw/with-texture [tex (font-texture font)]
        (rl/set-texture-filter tex (int filter))))
    (assoc state :params {:filter filter})))

(defn draw-filter!
  [{:keys [params]}]
  (rl/draw-text "font texture filter: Q point / E linear" 20 50 18 rl/DARKGRAY)
  (rl/draw-text (if (= rl/TEXTURE-FILTER-POINT (:filter params))
                  "POINT: crisp pixels" "LINEAR: smoothed edges")
                20 90 24 rl/RED)
  (rl/draw-text "MAGNIFY" 80 170 64 rl/DARKGRAY)
  (rl/draw-text "MAGNIFY" 80 260 44 rl/BLUE)
  (rl/draw-text "The glyph atlas is a real Texture2D." 20 360 18 rl/GRAY))

(def scenes
  [{:name "DrawText" :source "text/text_format_text"
    :params {} :draw draw-default-text!}
   {:name "DrawTextEx" :source "text/text_font_loading"
    :params {:size 28.0} :update update-ex :draw draw-text-ex!}
   {:name "DrawTextPro" :source "text/text_words_alignment"
    :params {} :draw draw-text-pro!}
   {:name "input box" :source "text/text_input_box"
    :params {:buffer ""} :update update-input :draw draw-input!}
   {:name "wrap/bounds" :source "text/text_rectangle_bounds"
    :params {} :draw draw-bounds!}
   {:name "line spacing" :source "text/text_words_alignment"
    :params {:spacing 0} :update update-spacing :draw draw-spacing!}
   {:name "writing" :source "text/text_writing_anim"
    :params {} :draw draw-writing!}
   {:name "inline style" :source "text/text_inline_styling"
    :params {} :draw draw-inline-style!}
   {:name "font filters" :source "text/text_font_filters"
    :params {:filter rl/TEXTURE-FILTER-LINEAR}
    :update update-filter :draw draw-filter!}])

(showcase/defshowcase :l15
  {:title "Jolt + raylib - L15 text showcase"
   :background rl/RAYWHITE
   :setup setup-font!
   :teardown teardown-font!
   :footer "1-9: scene   [ ]: cycle   Q/E: tune   P: pause"})

(comment
  (start!)
  (stop!)
  (rt/pause!)
  (showcase/params! assoc :buffer "hello from nREPL")
  (rt/resume!))
