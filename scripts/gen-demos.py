#!/usr/bin/env python3
"""Regenerate src/lesson/demos.clj from the vendored raylib examples.

    python3 scripts/gen-demos.py

The generated namespace is pure data: lesson.catalog joins it with the :source
keys declared by each showcase scene to report coverage.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
EXAMPLES = ROOT / "vendor" / "raylib-6.0" / "examples"
OUT = ROOT / "src" / "lesson" / "demos.clj"

HEADER = '''(ns lesson.demos
  "Every official raylib 6.0 example shipped under vendor/, generated from the
   example directories. Pure data: the showcases declare which upstream example
   each scene ports, and `lesson.catalog/coverage` joins the two.

   Regenerate with `python3 scripts/gen-demos.py`.")

(def upstream
  "The vendored raylib 6.0 example tree under vendor/raylib-6.0/examples/.")

(def demos
  [
'''

FOOTER = '''  ])

(defn by-category
  "Pure: group the upstream demos by their raylib example directory."
  []
  (reduce (fn [m {:keys [category] :as d}]
            (update m category (fnil conj []) d))
          {} demos))

(defn names
  "Every upstream example name, handy for grepping a port."
  []
  (mapv :name demos))

(defn find-source
  "Pure: the upstream demo records whose source contains `fragment`."
  [fragment]
  (filterv #(re-find (re-pattern (str fragment)) (:source %)) demos))
'''

def main():
    rows = []
    for directory in sorted(EXAMPLES.iterdir()):
        if not directory.is_dir():
            continue
        for source in sorted(directory.glob("*.c")):
            rows.append((directory.name, source.stem))
    with OUT.open("w") as out:
        out.write(HEADER)
        for category, name in rows:
            out.write(f'   {{:category :{category} :name "{name}" :source "{category}/{name}"}}\n')
        out.write(FOOTER)
    print(f"wrote {len(rows)} demos to {OUT.relative_to(ROOT)}")

if __name__ == "__main__":
    main()
