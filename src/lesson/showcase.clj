(ns lesson.showcase
  "The teaching skeleton for a *module showcase*: one window, many switchable
   scenes, all driven by the same nREPL state atom.

   A scene is a plain map:

     {:name \"basic shapes\"          ; shown in the header
      :source \"shapes/shapes_basic_shapes\"  ; upstream example it ports
       :params {}                     ; default REPL-editable parameters
       :fidelity :representative      ; optional honesty label (see catalog)
       :update (fn [state dt] state)  ; optional
       :draw   (fn [state] nil)}      ; optional

   `defshowcase` registers a normal lesson.runtime spec. The shared state is a
   map with :scene (index), :t (elapsed seconds) and :params (the scene's own
   knobs), so from a paused REPL you can switch scenes or tune a parameter and
   see the next frame immediately:

     (require '[lesson.runtime :as rt] '[lesson.showcase :as sc])
     (rt/pause!)
     (sc/select! 3)
     (swap! rt/state update :params assoc :count 40)
     (rt/resume!)

   Number keys 1..9, 0, - and = pick up to 12 scenes; [ and ] step through
   them. F still toggles fullscreen and P still pauses, because the spec goes
   through runtime. The header's second line lists the current `:params`
   so you can see which knobs `(sc/params! assoc ...)` will change."
  (:require [lesson.runtime :as rt]
            [raylib.ffi :as rl]))

(defonce registries (atom {}))

(defn register!
  "Remember the scenes of lesson `id` so REPL helpers can find them."
  [id scenes]
  (swap! registries assoc id scenes)
  id)

(defn scenes
  "The scene vector registered for `id` (nil for an unknown lesson)."
  [id]
  (get @registries id))

(defn select
  "Pure: clamp a requested scene index into [0, count)."
  [n count]
  (if (<= count 0)
    0
    (max 0 (min (dec count) (int n)))))

(defn initial-state
  "State shared by every scene in a showcase."
  [scenes]
  {:scene 0
   :t 0.0
   :params (or (:params (first scenes)) {})})

(defn scene-at
  "The scene map currently selected by `state`."
  [scenes state]
  (nth scenes (select (:scene state 0) (count scenes))))

(defn- next-scene-state
  "Pure: apply a scene index change and load that scene's default params."
  [scenes state idx]
  (let [i (select idx (count scenes))
        target (nth scenes i)]
    (-> state
        (assoc :scene i :t 0.0 :params (or (:params target) {})))))

(defn step
  "One frame: handle scene keys, advance time, then delegate to the scene.
   `pressed?` is injected so this stays pure in tests."
  [scenes state dt pressed?]
  (let [n (count scenes)
        scene-keys [49 50 51 52 53 54 55 56 57 48 45 61]
        digit (some (fn [[i key]]
                      (when (pressed? key) i))
                    (map-indexed vector (take n scene-keys)))
        state (cond
                (some? digit) (next-scene-state scenes state digit)
                (pressed? 91) (next-scene-state scenes state (dec (:scene state 0)))
                (pressed? 93) (next-scene-state scenes state (inc (:scene state 0)))
                :else state)
        state (update state :t (fn [t] (+ (double (or t 0.0)) (double dt))))
        scene (scene-at scenes state)]
    (if-let [f (:update scene)]
      (f state dt)
      state)))

(defn step!
  "The spec-facing arity: key presses come from raylib."
  [scenes state dt]
  (step scenes state dt rl/is-key-pressed))

(defn param-preview
  "Pure: short printable form of one param value for the HUD."
  [v]
  (cond
    (nil? v) "nil"
    (or (boolean? v) (keyword? v) (number? v)) (str v)
    (string? v) (if (> (count v) 12) (str (subs v 0 9) "...") v)
    (map? v) "{...}"
    (coll? v) (str "[" (count v) "]")
    :else "?"))

(defn format-params
  "Pure: one-line HUD for the current scene's `:params`. Collections are
   summarised so a particle buffer cannot flood the bar."
  [params]
  (if (or (nil? params) (empty? params))
    "params: (none)   (sc/params! assoc :k v)"
    (let [parts (map (fn [[k v]]
                       (str (name k) "=" (param-preview v)))
                     (sort-by (comp name key) params))
          line (str "params: " (apply str (interpose "  " parts))
                    "   (sc/params! assoc :k v)")]
      (if (> (count line) 96)
        (str (subs line 0 93) "...")
        line))))

(defn- draw-header!
  "Scene picker plus the current `:params` line. Runtime adds the footer."
  [scenes state]
  (let [width (rl/get-screen-width)
        current (:scene state 0)]
    (rl/draw-rectangle 0 0 width 48 (rl/rgba 8 12 18 205))
    (dotimes [i (min 9 (count scenes))]
      (let [label (str (inc i) " " (:name (nth scenes i) "scene"))
            x (+ 12 (* i 88))]
        (rl/draw-text label x 8 14
                      (if (= i current) rl/YELLOW rl/LIGHTGRAY))))
    (rl/draw-text (str (inc current) "/" (count scenes)
                       (when (> (count scenes) 9) "  0/-/= for 10-12"))
                  (- width 210) 8 13 rl/WHITE)
    (rl/draw-text (format-params (:params state)) 12 28 12 rl/GRAY)))

(defn render!
  "Draw the active scene, then the picker on top."
  [scenes state]
  (when-let [f (:draw (scene-at scenes state))]
    (f state))
  (draw-header! scenes state))

;; --- REPL helpers -----------------------------------------------------------

(defn current-id
  "The lesson id currently running, or nil."
  []
  (:lesson (rt/status)))

(defn current
  "The scene record currently on screen (in the running lesson)."
  []
  (when-let [id (current-id)]
    (scene-at (scenes id) @rt/state)))

(defn select!
  "REPL equivalent of pressing a digit key. Works while paused."
  [n]
  (when-let [id (current-id)]
    (swap! rt/state next-scene-state (scenes id) n))
  (select n (if-let [id (current-id)] (count (scenes id)) 0)))

(defn params!
  "REPL equivalent of tuning a scene knob: (sc/params! assoc :count 40)."
  [f & args]
  (apply swap! rt/state update :params f args)
  (:params @rt/state))

(defn help-data
  "Compact description of the running showcase: lesson id, current scene,
   its upstream source/fidelity and the keys/REPL helpers available now."
  []
  (let [id (current-id)
        ss (when id (scenes id))
        st @rt/state
        scene (when ss (scene-at ss st))]
    {:lesson id
     :scene (:scene st)
     :name (:name scene)
     :source (:source scene)
     :fidelity (when scene (:fidelity scene :representative))
     :params (:params st)
     :keys ["1-9 select scene" "[ ] cycle" "F fullscreen" "P pause"]
     :repl-helpers ["sc/select!" "sc/params!" "sc/current" "rt/inspect"]}))

(defn help!
  "Print a short guide for the lesson on screen. Returns `help-data` so a
   script can inspect the same values."
  []
  (let [data (help-data)]
    (println "lesson:" (:lesson data) "scene:" (:scene data) (:name data))
    (println "source:" (:source data) "fidelity:" (:fidelity data))
    (println "keys:  1-9 select   [ ] cycle   F fullscreen   P pause")
    (println "REPL:  (sc/select! n) (sc/params! assoc :k v) (sc/current) (rt/inspect)")
    data))

(defmacro defshowcase
  "Register `id` as a showcase with the scenes from the calling namespace.

   The lesson form is

     (showcase/defshowcase :l17
       {:title \"...\" :background rl/RAYWHITE :setup setup!})

   so the options map is the only argument after the id and that lesson's
   `scenes` var supplies the scene vector. A literal scene vector followed by
   keyword options also works, which is handy in a scratch REPL."
  [id & args]
  (let [[scenes-expr opts] (if (and (seq args) (vector? (first args)))
                             [(first args) (rest args)]
                             [`~'scenes args])
        options (if (and (= 1 (count opts)) (map? (first opts)))
                  (first opts)
                  (apply hash-map opts))]
    `(do
       (register! ~id ~scenes-expr)
       (rt/register! ~id
         (merge {:width 800
                 :height 450
                 :fps 60
                 :background rl/RAYWHITE
                 :initial-state (initial-state ~scenes-expr)
                 :update (fn [s# dt#] (step! ~scenes-expr s# dt#))
                 :draw (fn [s#] (render! ~scenes-expr s#))
                 :footer "1-9: scene   [ ]: cycle"}
                ~options))
       (defn start! [] (rt/start! ~id))
       (defn stop! [] (rt/stop!))
       (defn -main [& _] (rt/run-lesson! ~id)))))
