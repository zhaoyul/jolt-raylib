#!/usr/bin/env bb
(ns check-readme-links
  "Validate Org file links in README.org and HACKING.org.
   Supports numeric line anchors, literal substring anchors and plain files.
   Run with: bb scripts/check_readme_links.bb")

(require '[clojure.java.io :as io]
         '[clojure.string :as str])

(def root
  (-> *file* io/file .getCanonicalFile .getParentFile .getParentFile))
(def docs ["README.org" "HACKING.org"])
(def link-re #"\[\[file:([^\]]+)\]\[([^\]]*)\]\]")

(defn check-doc [doc-name]
  (let [doc (io/file root doc-name)
        links (re-seq link-re (slurp doc))
        problems (atom [])
        numeric (atom 0)
        searched (atom 0)]
    (doseq [[_ target _] links]
      (let [separator (str/index-of target "::")
            path-str (if separator (subs target 0 separator) target)
            anchor (when separator (subs target (+ separator 2)))
            path (io/file root path-str)]
        (cond
          (not (.exists path))
          (swap! problems conj (format "%s: missing file: %s" doc-name path-str))

          (str/blank? anchor) nil

          :else
          (let [content (slurp path)]
            (if (re-matches #"\d+" anchor)
              (do
                (swap! numeric inc)
                (let [n (Long/parseLong anchor)
                      lines (count (str/split-lines content))]
                  (when-not (<= 1 n lines)
                    (swap! problems conj
                           (format "%s: line out of range: %s" doc-name target)))))
              (do
                (swap! searched inc)
                (when-not (str/includes? content anchor)
                  (swap! problems conj
                         (format "%s: anchor not found: %s" doc-name target)))))))))
    (println (format "%s: %d file links (%d line, %d search, %d plain)"
                     doc-name (count links) @numeric @searched
                     (- (count links) @numeric @searched)))
    @problems))

(defn -main [& _]
  (let [problems (mapcat (fn [doc]
                           (if (.exists (io/file root doc))
                             (check-doc doc)
                             [(str "missing doc: " doc)]))
                         docs)]
    (if (seq problems)
      (do
        (println (format "problems: %d" (count problems)))
        (doseq [problem problems] (println (str "  " problem)))
        (System/exit 1))
      (println "all links resolve"))))

(apply -main *command-line-args*)
