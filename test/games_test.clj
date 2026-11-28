(ns games-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.sfx :as sfx]
            [l07-paint :as paint]
            [l08-snake :as snake]
            [l09-tetris :as tetris]
            [l10-flappy :as flappy]
            [l11-tanks :as tanks]
            [raylib.ffi :as rl]))

;; ---------------------------------------------------------------------------
;; L07 paint
;; ---------------------------------------------------------------------------

(deftest paint-rules
  (is (= [] (:strokes paint/initial-state)))
  (let [s (paint/append-stroke [] 1 2 3 4 6.0 42)]
    (is (= 1 (count s)))
    (is (= {:x1 1 :y1 2 :x2 3 :y2 4 :size 6.0 :color 42} (first s))))
  (is (= 7 (paint/pick-color 7 2)))
  (is (nil? (paint/pick-color 7 nil))))

;; ---------------------------------------------------------------------------
;; L08 snake
;; ---------------------------------------------------------------------------

(deftest snake-rules
  (is (snake/inside? [0 0]))
  (is (snake/inside? [19 14]))
  (is (not (snake/inside? [-1 0])))
  (is (not (snake/inside? [20 0])))
  (is (snake/opposite? [-1 0] [1 0]))
  (is (not (snake/opposite? [0 1] [1 0])))
  (is (= [0 1] (:next-dir (snake/turn snake/initial-state [0 1]))))
  (is (= (:dir snake/initial-state)
         (:next-dir (snake/turn snake/initial-state [-1 0])))))

(deftest snake-step
  (testing "plain move keeps the tail length"
    (let [s (snake/step-world snake/initial-state [])]
      (is (= [6 7] (first (:snake s))))
      (is (= 3 (count (:snake s))))
      (is (nil? (:event s)))))
  (testing "eating grows and respawns food off the snake"
    (let [s (assoc snake/initial-state :food [6 7])
          next-state (snake/step-world s [0.5 0.5])]
      (is (= 4 (count (:snake next-state))))
      (is (= 1 (:score next-state)))
      (is (= :eat (:event next-state)))
      (is (= [10 7] (:food next-state)))))
  (testing "wall crash ends the game"
    (let [s (assoc snake/initial-state :snake [[19 7] [18 7]])
          next-state (snake/step-world s [])]
      (is (true? (:game-over? next-state)))
      (is (= :crash (:event next-state)))))
  (testing "food placement skips occupied cells"
    (is (= [10 7] (snake/place-food [[0 0]] [0.5 0.5])))
    (is (= [2 1] (snake/place-food [[0 0]] [0.0 0.0 0.1 0.1])))))

;; ---------------------------------------------------------------------------
;; L09 tetris
;; ---------------------------------------------------------------------------

(deftest tetris-shapes
  (is (= 4 (count (tetris/rotations :T))))
  (is (= 1 (count (tetris/rotations :O))))
  (is (= [[0 0] [1 0] [2 0] [3 0]]
         (tetris/piece-cells {:kind :I :rot 0})))
  (is (every? #(<= 0 (first %) 3) (tetris/piece-cells {:kind :I :rot 1})))
  (is (= 4 (count (tetris/piece-cells {:kind :T :rot 3}))))
  (is (= (set tetris/kinds)
         (set (tetris/shuffle-with tetris/kinds [0.5 0.5 0.5 0.5 0.5 0.5 0.5])))))

(deftest tetris-board
  (let [game (tetris/fresh-game [0.1 0.2 0.3 0.4 0.5 0.6 0.7 0.8 0.9])]
    (is (= 200 (count (:board game))))
    (is (tetris/fits? (:board game) (:piece game)))
    (is (= 6 (:x (:piece (tetris/move-piece game 1 0)))))
    (is (= 1 (:rot (:piece (tetris/rotate-piece game)))))
    (let [dropped (tetris/hard-drop game [0.1 0.2 0.3 0.4 0.5 0.6])]
      (is (pos? (count (filter pos? (:board dropped)))))
      (is (>= (:score dropped) 10))))
  (testing "line clear shifts rows down"
    (let [b (vec (concat (vec (repeat 10 1)) (repeat 190 0)))
          [b2 n] (tetris/clear-lines b)]
      (is (= 1 n))
      (is (= 200 (count b2)))
      (is (zero? (count (filter pos? b2))))))
  (testing "a non-full board is unchanged"
    (let [b (assoc tetris/empty-board 5 3)]
      (is (= [b 0] (tetris/clear-lines b))))))

;; ---------------------------------------------------------------------------
;; L10 flappy bird
;; ---------------------------------------------------------------------------

(deftest flappy-rules
  (is (flappy/pipe-hit? 100 {:x 100 :gap 180}))
  (is (not (flappy/pipe-hit? 240 {:x 100 :gap 180})))
  (is (= 60 (:gap (flappy/new-pipe 500 0.0))))
  (is (= 190 (:gap (flappy/new-pipe 500 1.0)))))

(deftest flappy-step
  (testing "flap sets upward velocity, gravity accelerates"
    (is (= flappy/flap-v (:v (flappy/step-world flappy/initial-state 0.016 true 0.5))))
    (is (> (:v (flappy/step-world flappy/initial-state 0.016 false 0.5)) 0)))
  (testing "ground collision ends the game"
    (let [s (assoc flappy/initial-state :y 395.0 :v 100.0)
          next-state (flappy/step-world s 0.016 false 0.5)]
      (is (true? (:game-over? next-state)))
      (is (= :crash (:event next-state)))))
  (testing "passing a pipe scores once"
    (let [s (assoc flappy/initial-state
                   :y 240.0 :v 0.0
                   :pipes [{:x 90.0 :gap 180 :passed? false}])
          next-state (flappy/step-world s 0.016 false 0.5)]
      (is (= 1 (:score next-state)))
      (is (= :score (:event next-state)))
      (is (true? (:passed? (first (:pipes next-state))))))))

;; ---------------------------------------------------------------------------
;; L11 tank battle
;; ---------------------------------------------------------------------------

(deftest tank-rules
  (is (tanks/inside-world? 100 250))
  (is (not (tanks/inside-world? 5 250)))
  (is (= 0.0 (tanks/angle-for 1 0)))
  (is (= 90.0 (tanks/angle-for 0 1)))
  (is (tanks/wall-at? #{[5 3]} 220 190))
  (let [p {:x 100.0 :y 250.0 :angle 0.0}
        moved (tanks/move-tank #{} p 1 0 0.1)]
    (is (= 115.0 (:x moved)))
    (is (= 0.0 (:angle moved))))
  (let [b (tanks/fire {:x 100.0 :y 250.0 :angle 0.0} true)]
    (is (true? (:friendly? b)))
    (is (> (:vx b) 300))
    (is (< (Math/abs (:vy b)) 1e-9))))

(deftest tank-bullets
  (testing "a bullet destroys the wall it hits"
    (let [b {:x 220.0 :y 190.0 :vx 0.0 :vy 0.0 :friendly? true}
          [walls bullets] (tanks/advance-bullets #{[5 3]} [b] 0.01)]
      (is (empty? walls))
      (is (empty? bullets))))
  (testing "a friendly bullet removes an enemy and scores"
    (let [s (assoc tanks/initial-state
                   :bullets [{:x 680.0 :y 110.0 :vx 0.0 :vy 0.0 :friendly? true}]
                   :enemies [{:x 680.0 :y 110.0 :angle 180.0 :cooldown 99.0}])
          next-state (tanks/step-world s 0.016 {:dx 0 :dy 0 :fire? false})]
      (is (= 1 (:score next-state)))
      (is (empty? (:enemies next-state)))
      (is (= :hit (:event next-state)))))
  (testing "an enemy bullet costs a life"
    (let [s (assoc tanks/initial-state
                   :bullets [{:x 100.0 :y 250.0 :vx 0.0 :vy 0.0 :friendly? false}]
                   :enemies (mapv #(assoc % :cooldown 99.0) (:enemies tanks/initial-state)))
          next-state (tanks/step-world s 0.016 {:dx 0 :dy 0 :fire? false})]
      (is (= 2 (:lives next-state)))
      (is (= :hurt (:event next-state)))))
  (testing "enemies fire when their cooldown expires"
    (let [s (assoc tanks/initial-state
                   :bullets []
                   :enemies [{:x 680.0 :y 110.0 :angle 180.0 :cooldown 0.01}])
          next-state (tanks/step-world s 0.02 {:dx 0 :dy 0 :fire? false})]
      (is (= 1 (count (:bullets next-state))))
      (is (false? (:friendly? (first (:bullets next-state)))))
      (is (> 1.3 (:cooldown (first (:enemies next-state)))))))
  (testing "clearing all enemies wins"
    (let [s (assoc tanks/initial-state
                   :bullets [{:x 680.0 :y 110.0 :vx 0.0 :vy 0.0 :friendly? true}]
                   :enemies [{:x 680.0 :y 110.0 :angle 180.0 :cooldown 99.0}])
          next-state (tanks/step-world s 0.016 {:dx 0 :dy 0 :fire? false})]
      (is (= :won (:status next-state))))))

;; ---------------------------------------------------------------------------
;; Terminal states must not replay their last event every frame
;; ---------------------------------------------------------------------------

(deftest tanks-win-sound-plays-once
  (let [calls (atom [])
        player {:x 200.0 :y 250.0 :angle 0.0 :cooldown 10.0}
        enemy {:x 200.0 :y 250.0 :angle 180.0 :cooldown 10.0}
        s (assoc tanks/initial-state
                 :player player
                 :enemies [enemy]
                 :bullets [(tanks/fire player true)])]
    (with-redefs [rl/is-key-pressed (fn [_] false)
                  rl/is-key-down (fn [_] false)
                  rl/is-mouse-button-down (fn [_] false)
                  sfx/play! (fn [k] (swap! calls conj k))]
      (let [won (tanks/update-state! s 0.016)]
        (is (= :won (:status won)))
        (is (= [:hit] @calls))
        (is (nil? (:event won)))
        (tanks/update-state! won 0.016)
        (is (= [:hit] @calls))))))

(deftest flappy-crash-sound-plays-once
  (let [calls (atom [])
        s (assoc flappy/initial-state :y flappy/ground-y :v 100.0)]
    (with-redefs [rl/is-key-pressed (fn [_] false)
                  rl/is-mouse-button-pressed (fn [_] false)
                  sfx/play! (fn [k] (swap! calls conj k))]
      (let [over (flappy/update-state! s 0.016)]
        (is (true? (:game-over? over)))
        (is (= [:crash] @calls))
        (is (nil? (:event over)))
        (flappy/update-state! over 0.016)
        (is (= [:crash] @calls))))))

(deftest tetris-event-is-consumed-once
  (let [calls (atom [])
        game (assoc (tetris/fresh-game [0.1 0.2 0.3 0.4 0.5 0.6 0.7 0.8 0.9])
                    :event :lock)]
    (with-redefs [rl/is-key-pressed (fn [_] false)
                  rl/is-key-down (fn [_] false)
                  sfx/play! (fn [k] (swap! calls conj k))]
      (let [next-state (tetris/update-state! game 0.016)]
        (is (= 1 (count @calls)))
        (is (nil? (:event next-state)))
        (tetris/update-state! next-state 0.016)
        (is (= 1 (count @calls)))))))

(deftest snake-crash-event-is-cleared
  (let [calls (atom [])
        game (assoc snake/initial-state :game-over? true :event :crash)]
    (with-redefs [rl/is-key-pressed (fn [_] false)
                  rl/is-key-down (fn [_] false)
                  sfx/play! (fn [k] (swap! calls conj k))]
      (let [next-state (snake/update-state! game 0.016)]
        (is (nil? (:event next-state)))
        (is (empty? @calls))))))
