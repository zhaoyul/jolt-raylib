#!/usr/bin/env bb
(ns gen-demos
  "Regenerate src/lesson/demos.clj from vendored raylib examples.
   The output is pure data joined with showcase :source values by lesson.catalog.
   Run with: bb scripts/gen_demos.bb")

(require '[clojure.java.io :as io]
         '[clojure.string :as str])

(def root
  (-> *file* io/file .getCanonicalFile .getParentFile .getParentFile))
(def examples (io/file root "vendor/raylib-6.0/examples"))
(def output (io/file root "src/lesson/demos.clj"))

(def header-lines
  ["(ns lesson.demos"
   "  \"Every official raylib 6.0 example shipped under vendor/, generated from the"
   "   example directories. Pure data: the showcases declare which upstream example"
   "   each scene ports, and `lesson.catalog/coverage` joins the two."
   ""
   "   Regenerate with `bb scripts/gen_demos.bb`.\")"
   ""
   "(def upstream"
   "  \"The vendored raylib 6.0 example tree under vendor/raylib-6.0/examples/.\")"
   ""
   "(def demos"
   "  ["])

(def footer-lines
  ["  ])"
   ""
   "(defn by-category"
   "  \"Pure: group the upstream demos by their raylib example directory.\""
   "  []"
   "  (reduce (fn [m {:keys [category] :as d}]"
   "            (update m category (fnil conj []) d))"
   "          {} demos))"
   ""
   "(defn names"
   "  \"Every upstream example name, handy for grepping a port.\""
   "  []"
   "  (mapv :name demos))"
   ""
   "(defn find-source"
   "  \"Pure: the upstream demo records whose source contains `fragment`.\""
   "  [fragment]"
   "  (filterv #(re-find (re-pattern (str fragment)) (:source %)) demos))"])

(defn source-files
  []
  (for [directory (sort-by #(.getName %) (filter #(.isDirectory %) (or (seq (.listFiles examples)) [])))
        source (sort-by #(.getName %) (filter #(and (.isFile %) (str/ends-with? (.getName %) ".c"))
                                               (or (seq (.listFiles directory)) [])))]
    [(.getName directory) (subs (.getName source) 0 (- (count (.getName source)) 2))]))

(defn -main
  [& _]
  (when-not (.isDirectory examples)
    (binding [*out* *err*]
      (println "error: missing raylib examples directory" (.getPath examples)))
    (System/exit 2))
  (let [rows (source-files)
        content (str (str/join "\n" header-lines) "\n"
                     (apply str (map (fn [[category name]]
                                       (format "   {:category :%s :name \"%s\" :source \"%s/%s\"}\n"
                                               category name category name))
                                     rows))
                     (str/join "\n" footer-lines) "\n")]
    (spit output content)
    (println (format "wrote %d demos to src/lesson/demos.clj" (count rows)))))

(apply -main *command-line-args*)
