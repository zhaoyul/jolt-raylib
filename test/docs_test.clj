(ns docs-test
  "README.org and HACKING.org use Org file links with literal search anchors
   so jumps survive code movement. Keep those links honest without loading
   the game runtime."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(def link-re #"\[\[file:([^\]]+)\]\[([^\]]*)\]\]")

(def docs ["README.org" "HACKING.org"])

(defn- targets
  [doc]
  (for [[_ target _] (re-seq link-re (slurp doc))]
    target))

(defn- check-target
  [doc target]
  (let [[path separator anchor] (.split target "::" -1)
        file (io/file path)]
    (is (.exists file) (str doc " missing file: " path))
    (when (and separator (seq anchor))
      (let [content (slurp file)]
        (if (re-matches #"\d+" anchor)
          (let [n (Integer/parseInt anchor)
                lines (count (str/split-lines content))]
            (is (<= 1 n lines) (str doc " line out of range: " target)))
          (is (.contains content anchor)
              (str doc " anchor not found: " target)))))))

(deftest org-file-links-resolve
  (doseq [doc docs]
    (testing doc
      (let [links (vec (targets doc))]
        (is (seq links) (str doc " still has file: links"))
        (doseq [target links]
          (check-target doc target))))))
