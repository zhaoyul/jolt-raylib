(ns l09-tetris
  "Lesson 9: Tetris. Board, 7-bag randomizer, rotation, line clears and scoring
   live in pure functions; the lesson itself is only input + drawing.

    jolt -m l09-tetris

    (require 'l09-tetris)
    (l09-tetris/start!)     ; future returns immediately
    (l09-tetris/stop!)
    (l09-tetris/clear-lines (vec (repeat 180 1)))

  Homework: draw a ghost piece at the hard-drop row; C holds/swaps a
  piece; REPL-assert a two-line clear."
  (:require [lesson.gfx :as gfx]
            [lesson.sfx :as sfx]
            [raylib.ffi :as rl]
            [lesson.runtime :as runtime]))

(def cols 10)
(def rows 20)
(def cell 22)
(def ox 270)
(def oy 20)
(def empty-board (vec (repeat (* cols rows) 0)))
(def kinds [:I :O :T :S :Z :J :L])
(def line-scores [0 100 300 500 800])

(def shapes
  {:I [[0 0] [1 0] [2 0] [3 0]]
   :O [[0 0] [1 0] [0 1] [1 1]]
   :T [[0 0] [1 0] [2 0] [1 1]]
   :S [[1 0] [2 0] [0 1] [1 1]]
   :Z [[0 0] [1 0] [1 1] [2 1]]
   :J [[0 0] [0 1] [1 1] [2 1]]
   :L [[2 0] [0 1] [1 1] [2 1]]})

(defn normalize
  [cells]
  (let [minx (apply min (map first cells))
        miny (apply min (map second cells))]
    (vec (map (fn [[x y]] [(- x minx) (- y miny)]) cells))))

(defn rotate-cells
  [cells]
  (normalize (map (fn [[x y]] [(- y) x]) cells)))

(defn rotations
  [kind]
  (let [base (normalize (get shapes kind))]
    (if (= kind :O) [base] (vec (take 4 (iterate rotate-cells base))))))

(defn piece-cells
  "Pure: occupied cells for a piece, relative to its origin."
  [{:keys [kind rot]}]
  (nth (rotations kind) (mod rot (count (rotations kind)))))

(defn shuffle-with
  "Pure Fisher-Yates using an explicit sequence of doubles."
  [coll rng]
  (loop [v (vec coll) rng rng i (dec (count v))]
    (if (neg? i)
      v
      (let [j (long (* (double (first rng)) (inc i)))
            tmp (nth v i)]
        (recur (-> v (assoc i (nth v j)) (assoc j tmp))
               (rest rng)
               (dec i))))))

(defn refill-bag
  [bag rng]
  (if (< (count bag) 2)
    (into bag (shuffle-with kinds rng))
    bag))

(defn make-piece
  [kind]
  {:kind kind :rot 0 :x (quot cols 2) :y 0})

(defn fresh-game
  [rng]
  (let [bag (refill-bag [] rng)
        [a b remaining] [(nth bag 0) (nth bag 1) (subvec bag 2)]]
    {:board empty-board
     :piece (make-piece a)
     :next b
     :bag remaining
     :score 0 :lines 0 :level 1
     :drop-acc 0.0 :event nil :game-over? false}))

(defn fits?
  "Pure: does every occupied cell sit in an empty in-bounds square?"
  [board {:keys [x y] :as piece}]
  (every? (fn [[cx cy]]
            (let [px (+ x cx) py (+ y cy)]
              (and (<= 0 px) (< px cols) (< py rows)
                   (zero? (nth board (+ (* py cols) px))))))
          (piece-cells piece)))

(defn place
  [board piece color-id]
  (let [{:keys [x y]} piece]
    (reduce (fn [b [cx cy]]
              (assoc b (+ (* y cols) (* cy cols) x cx) color-id))
            board (piece-cells piece))))

(defn clear-lines
  "Pure: remove full rows and return [board cleared-count]."
  [board]
  (let [full? (fn [r]
                (every? pos? (subvec board (* r cols) (* (inc r) cols))))
        full-rows (set (filter full? (range rows)))]
    (if (empty? full-rows)
      [board 0]
      [(vec (concat (repeat (* (count full-rows) cols) 0)
                    (mapcat (fn [r]
                              (subvec board (* r cols) (* (inc r) cols)))
                            (remove full-rows (range rows)))))
       (count full-rows)])))

(defn kind-index
  [kind]
  (or (first (keep-indexed (fn [i k] (when (= k kind) i)) kinds)) 0))

(defn lock-piece
  [s rng]
  (let [color-id (inc (kind-index (:kind (:piece s))))
        board (place (:board s) (:piece s) color-id)
        [board2 cleared] (clear-lines board)
        score (+ (:score s) (nth line-scores cleared 0))
        lines (+ (:lines s) cleared)
        level (inc (quot lines 10))
        bag (refill-bag (:bag s) rng)
        next-piece (make-piece (first bag))
        s (assoc s :board board2 :score score :lines lines :level level
                 :bag (subvec bag 1)
                 :piece next-piece
                 :event (if (pos? cleared) :clear :lock))]
    (if (fits? board2 next-piece) s (assoc s :game-over? true :event :top))))

(defn move-piece
  [s dx dy]
  (let [moved (-> (:piece s) (update :x + dx) (update :y + dy))]
    (if (fits? (:board s) moved) (assoc s :piece moved) s)))

(defn rotate-piece
  [s]
  (loop [kicks [0 -1 1 -2 2] s s]
    (if (empty? kicks)
      s
      (let [candidate (-> (:piece s)
                          (update :rot inc)
                          (update :x + (first kicks)))]
        (if (fits? (:board s) candidate)
          (assoc s :piece candidate)
          (recur (rest kicks) s))))))

(defn soft-step
  [s rng]
  (let [down (update (:piece s) :y inc)]
    (if (fits? (:board s) down)
      (assoc s :piece down)
      (lock-piece s rng))))

(defn hard-drop
  [s rng]
  (loop [s s]
    (let [down (update (:piece s) :y inc)]
      (if (fits? (:board s) down)
        (recur (assoc s :piece down :score (inc (:score s))))
        (lock-piece s rng)))))

(defn update-state!
  [s dt]
  (if (:game-over? s)
    (if (rl/is-key-pressed rl/KEY-R)
      (fresh-game (repeatedly rand))
      (assoc s :event nil))
    (let [rng (repeatedly rand)
          s (cond
              (rl/is-key-pressed rl/KEY-LEFT) (move-piece s -1 0)
              (rl/is-key-pressed rl/KEY-RIGHT) (move-piece s 1 0)
              (rl/is-key-pressed rl/KEY-UP) (rotate-piece s)
              (rl/is-key-pressed rl/KEY-SPACE) (hard-drop s rng)
              (rl/is-key-down rl/KEY-DOWN) (soft-step s rng)
              :else s)
          acc (+ (:drop-acc s) (double dt))
          interval (/ 0.8 (:level s))
          next-state (if (>= acc interval)
                       (soft-step (assoc s :drop-acc (- acc interval)) rng)
                       (assoc s :drop-acc acc))]
      (case (:event next-state)
        :lock (sfx/play! :lock)
        :clear (sfx/play! :clear)
        :top (sfx/play! :top)
        nil)
      ;; Only the event produced by this frame is played. Re-reading the
      ;; incoming state replayed the same :lock/:clear every frame.
      (assoc next-state :event nil))))

(def piece-colors
  [rl/CYAN rl/YELLOW rl/MAGENTA rl/GREEN rl/RED rl/BLUE rl/ORANGE])

(defn draw!
  [{:keys [board piece next score lines level game-over?]}]
  (gfx/draw-board! cols rows cell ox oy
                   (rl/rgba 18 18 24 255) (rl/rgba 24 24 32 255))
  (doseq [color-id (range 1 8)]
    (let [cells (for [i (range (count board))
                      :when (= color-id (nth board i))]
                  [(mod i cols) (quot i cols)])]
      (gfx/draw-cells! cells cell ox oy (nth piece-colors (dec color-id)))))
  (doseq [[cx cy] (piece-cells piece)]
    (gfx/draw-rounded-cell! (+ cx (:x piece)) (+ cy (:y piece))
                           cell ox oy 0.35
                           (nth piece-colors (kind-index (:kind piece)))))
  (rl/draw-text (str "next: " (name next)) 550 100 20 rl/DARKGRAY)
  (rl/draw-text (str "score " score) 550 150 20 rl/DARKGRAY)
  (rl/draw-text (str "lines " lines) 550 180 20 rl/DARKGRAY)
  (rl/draw-text (str "level " level) 550 210 20 rl/DARKGRAY)
  (when game-over?
    (gfx/draw-centered! "TOP OUT - press R" 250 28 rl/RED)))

(runtime/deflesson :l09
  {:title "Jolt + raylib - lesson 9: tetris"
   :width 800 :height 500
   :initial-state (fresh-game (repeatedly rand))
   :update update-state!
   :draw draw!
   :footer "left/right: move   up: rotate   down: soft   space: hard   R: restart"
   :setup (fn [] (sfx/setup! {:lock [220 0.07 :flat]
                              :clear [660 0.2 :up]
                              :top [120 0.3 :down]}))
   :teardown sfx/teardown!})

(comment
  (start!)
  (stop!)
  )
