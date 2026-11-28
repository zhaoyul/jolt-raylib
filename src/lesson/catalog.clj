(ns lesson.catalog
  "A small coverage report joining the generated upstream catalogue with the
   scenes actually ported by the showcase lessons.

     (require '[lesson.catalog :as catalog])
     (catalog/report!)  ; loads the showcase namespaces, then returns a map

   The join key is the `:source` string of a scene, e.g.
   \"shapes/shapes_splines_drawing\". Keeping it textual means the report works
   without loading any raylib window or audio device."
  (:require [lesson.demos :as demos]
            [lesson.showcase :as showcase]))

(def showcase-lessons
  "Showcase ids paired with the namespace that registers them."
  [[:l13 'l13-input]
   [:l14 'l14-core]
   [:l15 'l15-text]
   [:l16 'l16-textures]
   [:l17 'l17-shapes]
   [:l18 'l18-models3d]
   [:l19 'l19-shaders]
   [:l20 'l20-audio]])

(defn load-showcases!
  "Require each showcase namespace so its scenes are registered. Loading does
   not start a lesson: `start!` is only called by the REPL or -main."
  []
  (doseq [[_ ns-sym] showcase-lessons]
    (require ns-sym))
  (mapv first showcase-lessons))

(defn- known-sources
  []
  (set (map :source demos/demos)))

(defn category-coverage
  "Pure: map each upstream category to [ported total]."
  [sources]
  (let [selected (set sources)]
    (into (sorted-map)
          (for [[category items] (demos/by-category)]
            [category [(count (filter #(contains? selected (:source %)) items))
                       (count items)]]))))

(def fidelity-rank
  "Ordered honesty labels, weakest first. A scene without :fidelity is a
   representative port: it shows the upstream effect with simplified data."
  {:sketch 0 :representative 1 :full 2})

(def fidelity-levels [:sketch :representative :full])

(defn fidelity-of
  "The honesty label of `scene`, defaulting to :representative."
  [scene]
  (let [f (:fidelity scene :representative)]
    (if (contains? fidelity-rank f) f :representative)))

(defn- empty-fidelity-counts
  []
  {:sketch 0 :representative 0 :full 0})

(defn coverage
  "Pure: report how many upstream demos are represented by `scenes-by-id`.

   The old `:ported` count is every distinct known `:source`. `:fidelity`
   counts scenes; `:ported-fidelity` counts distinct sources by their best
   scene, so one full scene does not get hidden by a sketch on the same source."
  [scenes-by-id]
  (let [known (known-sources)
        scenes (mapcat val scenes-by-id)
        ported (into #{} (filter known) (map :source scenes))
        unknown (into #{} (remove known) (map :source scenes))
        total (count demos/demos)
        best-by-source (reduce
                         (fn [m scene]
                           (let [src (:source scene)]
                             (if (contains? known src)
                               (update m src (fn [old]
                                               (max (or old -1)
                                                    (get fidelity-rank
                                                         (fidelity-of scene)))))
                               m)))
                         {} scenes)
        ported-fidelity (reduce-kv
                          (fn [m _src rank]
                            (update m (nth fidelity-levels rank) inc))
                          (empty-fidelity-counts) best-by-source)
        scene-fidelity (reduce (fn [m scene]
                                 (update m (fidelity-of scene) inc))
                               (empty-fidelity-counts) scenes)]
    {:total total
     :ported (count ported)
     :scenes (count scenes)
     :ratio (double (/ (count ported) total))
     :sources (vec (sort ported))
     :unknown (vec (sort unknown))
     :fidelity scene-fidelity
     :ported-fidelity ported-fidelity
     :by-category (category-coverage ported)}))

(defn report!
  "Require the showcases and return their coverage as a plain map."
  []
  (let [ids (load-showcases!)]
    (coverage (into {} (map (fn [id] [id (showcase/scenes id)]) ids)))))