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

(defn coverage
  "Pure: report how many upstream demos are represented by `scenes-by-id`."
  [scenes-by-id]
  (let [known (known-sources)
        ported (into #{} (filter known)
                     (map :source (mapcat val scenes-by-id)))
        unknown (into #{} (remove known)
                      (map :source (mapcat val scenes-by-id)))
        total (count demos/demos)]
    {:total total
     :ported (count ported)
     :scenes (reduce + (map (comp count val) scenes-by-id))
     :ratio (double (/ (count ported) total))
     :sources (vec (sort ported))
     :unknown (vec (sort unknown))
     :by-category (category-coverage ported)}))

(defn report!
  "Require the showcases and return their coverage as a plain map."
  []
  (let [ids (load-showcases!)]
    (coverage (into {} (map (fn [id] [id (showcase/scenes id)]) ids)))))
