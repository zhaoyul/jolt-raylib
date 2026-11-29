#!/usr/bin/env bb
(ns check-ffi
  "Check hand-written FFI bindings against vendored raylib headers.
   Validates C symbols, kebab-case names, and scalar signatures. Struct,
   callback and opaque signatures are intentionally skipped.
   Usage: bb scripts/check_ffi.bb [--list]")

(require '[clojure.java.io :as io]
         '[clojure.string :as str])

(def root
  (-> *file* io/file .getCanonicalFile .getParentFile .getParentFile))
(def headers [(io/file root "vendor/raylib-6.0/src/raylib.h")
              (io/file root "vendor/raylib-6.0/src/rlgl.h")])
(def ffi-file (io/file root "src/raylib/ffi.clj"))
(def rlapi-re (re-pattern "^\\s*RLAPI\\s+(.+?)\\s*(\\**)([A-Za-z_]\\w*)\\s*\\((.*)\\)\\s*;\\s*$"))
(def defcfn-re (re-pattern "\\(ffi/defcfn\\s+([A-Za-z0-9_-]+)\\s+\"([^\"]+)\""))
(def keyword-re (re-pattern ":([A-Za-z0-9_-]+)"))

(def scalar-types
  {"void" #{":void"}
   "bool" #{":bool"}
   "int" #{":int"}
   "unsigned int" #{":uint"}
   "short" #{":short"}
   "unsigned short" #{":ushort"}
   "char" #{":char"}
   "unsigned char" #{":uchar"}
   "float" #{":float"}
   "double" #{":double"}
   "const char *" #{":string" ":pointer"}
   "char *" #{":string" ":pointer"}
   "unsigned char *" #{":pointer"}
   "const unsigned char *" #{":pointer"}
   "void *" #{":pointer"}
   "const void *" #{":pointer"}})

(defn strip-comments [text]
  (str/replace text #"(?s)/\*.*?\*/|//[^\r\n]*" ""))

(defn normalize-type [raw]
  (-> raw
      (str/replace "const" "")
      str/trim
      (str/replace #"\s+" " ")))

(defn split-params
  "Split a C parameter list on top-level commas; function pointers may nest."
  [raw]
  (if (str/blank? raw)
    []
    (loop [i 0 depth 0 start 0 parts []]
      (if (= i (count raw))
        (when (zero? depth)
          (conj parts (subs raw start i)))
        (let [ch (.charAt raw i)]
          (cond
            (and (= ch \,) (zero? depth))
            (recur (inc i) depth (inc i) (conj parts (subs raw start i)))

            (= ch \() (recur (inc i) (inc depth) start parts)
            (= ch \)) (if (zero? depth)
                        nil
                        (recur (inc i) (dec depth) start parts))
            :else (recur (inc i) depth start parts)))))))

(defn param-type
  "Drop a C parameter name while preserving pointer stars in its type."
  [raw]
  (let [text (str/join " " (str/split (str/trim raw) #"\s+"))
        pieces (str/split text #"\s+")]
    (cond
      (str/ends-with? text "*") (normalize-type text)
      (= 1 (count pieces)) text
      (str/starts-with? (last pieces) "*")
      (normalize-type (str (str/join " " (butlast pieces)) " " (last pieces)))
      :else (str/join " " (butlast pieces)))))

(defn header-signatures []
  (reduce
   (fn [signatures path]
     (when-not (.exists path)
       (binding [*out* *err*]
         (println "error: missing header" (.getPath path)))
       (System/exit 2))
     (reduce
      (fn [result raw-line]
        (if-let [[_ ret stars name args] (re-matches rlapi-re (str/trim raw-line))]
          (let [params (split-params args)
                params (if (= ["void"] params) [] params)]
            (if (nil? params)
              result
              (assoc result name
                     [(normalize-type (str ret stars)) (mapv param-type params)])))
          result))
      signatures
      (str/split-lines (strip-comments (slurp path)))))
   {}
   headers))

(defn matching-close
  [text start opener closer]
  (loop [i start depth 0]
    (if (>= i (count text))
      -1
      (let [ch (.charAt text i)
            depth (cond (= ch opener) (inc depth)
                        (= ch closer) (dec depth)
                        :else depth)]
        (if (and (= ch closer) (zero? depth))
          i
          (recur (inc i) depth))))))

(defn keyword-args [text]
  (mapv (fn [[_ k]] (str ":" k)) (re-seq keyword-re text)))

(defn bindings []
  (let [text (slurp ffi-file)
        matcher (.matcher defcfn-re text)]
    (loop [out []]
      (if (.find matcher)
        (let [start (.start matcher)
              symbol (.group matcher 1)
              cname (.group matcher 2)
              line (inc (count (re-seq #"\n" (subs text 0 start))))
              end (matching-close text start \( \))
              form (if (pos? end) (subs text start (inc end)) "")
              signature
              (when (and (seq form)
                         (not (str/includes? form "by-value"))
                         (not (str/includes? form ":struct")))
                (let [open (.indexOf form "[")
                      close (when (not (neg? open))
                              (matching-close form open \[ \]))]
                  (when (and close (pos? close))
                    (let [args (keyword-args (subs form (inc open) close))
                          returns (keyword-args (subs form (inc close)))]
                      (when (seq returns)
                        [(last returns) args])))))]
          (recur (conj out [symbol cname line signature])))
        out))))

(defn kebab [name]
  (-> name
      (str/replace #"(?<=[a-z])(?=[23]D\b)" "-")
      (str/replace #"(?<=[a-z0-9])(?=[A-Z])" "-")
      (str/replace #"(?<=[A-Z])(?=[A-Z][a-z])" "-")
      str/lower-case
      (str/replace #"-([23])-d\b" (fn [[_ n]] (str "-" n "d")))))

(defn signature-problem [signature header]
  (when (and signature header)
    (let [[jolt-ret jolt-args] signature
          [c-ret c-args] header
          expected-ret (get scalar-types c-ret)
          expected-args (mapv scalar-types c-args)]
      (when (and expected-ret (every? some? expected-args))
        (cond
          (not (contains? expected-ret jolt-ret))
          (format "return %s, C %s" jolt-ret c-ret)

          (not= (count jolt-args) (count expected-args))
          (format "arity %d, C %d" (count jolt-args) (count expected-args))

          :else
          (some (fn [[index actual allowed c-type]]
                  (when-not (contains? allowed actual)
                    (format "arg %d %s, C %s" (inc index) actual c-type)))
                (map vector (range) jolt-args expected-args c-args)))))))

(defn usage []
  (println "usage: bb scripts/check_ffi.bb [--list]")
  (println "  --list  also list unbound header functions"))

(defn -main [& args]
  (cond
    (some #{"--help" "-h"} args) (do (usage) (System/exit 0))
    (some #(not= % "--list") args)
    (do (binding [*out* *err*] (println "error: unknown argument" (first (remove #{"--list"} args))))
        (usage)
        (System/exit 2)))
  (let [signatures (header-signatures)
        bound (bindings)
        broken (atom [])
        mismatched (atom [])
        bad-signatures (atom [])
        checked (atom 0)]
    (doseq [[sym cname line signature] bound]
      (when-not (contains? signatures cname)
        (swap! broken conj [line sym cname]))
      (let [expected (kebab cname)]
        (when-not (= sym expected)
          (swap! mismatched conj [line sym cname expected])))
      (if-let [problem (signature-problem signature (get signatures cname))]
        (swap! bad-signatures conj [line sym problem])
        (when (and signature (contains? signatures cname))
          (swap! checked inc))))
    (let [bound-names (set (map second bound))
          unbound (sort (remove bound-names (keys signatures)))]
      (println (format "headers: %d RLAPI functions" (count signatures)))
      (println (format "bindings: %d ffi/defcfn forms (%d scalar signatures checked)"
                       (count bound) @checked))
      (println (format "unbound header functions: %d (informational)" (count unbound)))
      (when (seq @broken)
        (println "\nbindings whose C symbol is not in raylib.h / rlgl.h:")
        (doseq [[line sym cname] @broken]
          (println (format "  src/raylib/ffi.clj:%d  %s -> %s" line sym cname))))
      (when (seq @mismatched)
        (println "\nbindings whose Clojure name is not conventional kebab-case:")
        (doseq [[line sym cname expected] @mismatched]
          (println (format "  src/raylib/ffi.clj:%d  %s for %s (expected %s)"
                           line sym cname expected))))
      (when (seq @bad-signatures)
        (println "\nbindings with a scalar signature that differs from the header:")
        (doseq [[line sym problem] @bad-signatures]
          (println (format "  src/raylib/ffi.clj:%d  %s: %s" line sym problem))))
      (when (and (some #{"--list"} args) (seq unbound))
        (println "\nunbound header functions:")
        (doseq [name unbound] (println (str "  " name))))
      (System/exit (if (or (seq @broken) (seq @mismatched) (seq @bad-signatures)) 1 0)))))

(apply -main *command-line-args*)
