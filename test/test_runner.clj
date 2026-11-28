(ns test-runner
  "One-command test entry: jolt -M:test"
  (:require [clojure.test :as t]
            games-test
            lesson.helpers-test
            lesson.models-test
            lesson.runtime-test
            raylib.ffi-test))

(defn -main [& _]
  (let [{:keys [fail error]} (t/run-tests
                              'raylib.ffi-test
                              'lesson.runtime-test
                              'lesson.helpers-test
                              'lesson.models-test
                               'games-test)]
    (System/exit (if (zero? (+ fail error)) 0 1))))
