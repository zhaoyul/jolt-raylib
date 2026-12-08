(ns hooks.jolt-ffi
  (:require [clj-kondo.hooks-api :as api]))

(defn- arity-node
  "Build ([p ...] (let [_ [p ...]] nil)): params are referenced so
  unused-binding stays quiet; the nil body keeps return-type
  inference from being poisoned by the generated code."
  [param-names]
  (let [tokens (map api/token-node param-names)
        ;; (do p0 p1 ...) references every param (keeps unused-binding
        ;; quiet) and returns the last one (:any), so call sites don't
        ;; get bogus type-mismatch errors. 0-arity fns throw, which
        ;; kondo treats as non-returning.
        body (if (seq tokens)
               (api/list-node (into [(api/token-node 'do)] tokens))
               (api/list-node [(api/token-node 'clojure.core/throw)
                               (api/list-node
                                [(api/token-node 'clojure.core/ex-info)
                                 (api/string-node "unreachable")
                                 (api/map-node {})])]))]
    (api/list-node [(api/vector-node tokens) body])))

(defn defcfn
  "Expand (ffi/defcfn name \"CName\" [:int :int] :void) into
  (defn name ([p0 p1] ...)).

  A [:by-value ...] return spec means Jolt takes an extra caller-
  allocated out pointer as the FIRST argument (see HACKING.org,
  结构体返回值). clj-kondo only checks arity, so this covers the
  single load-texture call that passes the pointer last as well."
  [{:keys [node]}]
  (let [[_ name-node _cname-node sig-node ret-node] (:children node)
        n (count (:children sig-node))
        base (map #(symbol (str "p" %)) (range n))
        params (if (api/vector-node? ret-node)
                 (cons 'out base)
                 base)]
    {:node (api/list-node
            [(api/token-node 'clojure.core/defn)
             name-node
             (arity-node params)])}))
