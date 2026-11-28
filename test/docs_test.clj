(ns docs-test
  "README.org uses Org file links with literal search anchors so jumps survive
   code movement. Keep those links honest without a Python dependency."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(def link-re #"\[\[file:([^\]]+)\]\[([^\]]*)\]\]")

(defn- targets
  []
  (for [[_ target _] (re-seq link-re (slurp "README.org"))]
    target))

(deftest readme-file-links-resolve
  (let [links (vec (targets))]
    (testing "the course guide still links directly into source files"
      (is (> (count links) 150)))
    (doseq [target links]
      (let [[path separator anchor] (.split target "::" -1)
            file (io/file path)]
        (is (.exists file) (str "missing file: " path))
        (when (and separator (seq anchor))
          (let [content (slurp file)]
            (if (re-matches #"\d+" anchor)
              (let [n (Integer/parseInt anchor)
                    lines (count (str/split-lines content))]
                (is (<= 1 n lines) (str "line out of range: " target)))
              (is (.contains content anchor) (str "anchor not found: " target)))))))))
