(ns test-runner
  "One-command test entry: jolt -M:test"
  (:require [clojure.test :as t]
             docs-test
             games-test
             l18-picking-test
             l20-audio-test
             lesson.catalog-test
             lesson.draw-test
             lesson.helpers-test
             lesson.math-test
             lesson.models-test
             lesson.registration-test
             lesson.runtime-test
             lesson.showcase-test
             lesson.spectrum-test
             raylib.ffi-test))

(defn -main [& _]
  (let [{:keys [fail error]} (t/run-tests
                               'raylib.ffi-test
                               'lesson.runtime-test
                               'lesson.helpers-test
                               'lesson.models-test
                               'lesson.math-test
                               'lesson.draw-test
                               'lesson.spectrum-test
                               'lesson.showcase-test
                               'lesson.catalog-test
                               'lesson.registration-test
                               'l20-audio-test
                               'docs-test
                               'games-test
                               'l18-picking-test)]
    (System/exit (if (zero? (+ fail error)) 0 1))))
