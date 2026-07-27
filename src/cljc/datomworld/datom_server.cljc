(ns datomworld.datom-server
  (:require [dao.db :as db]
            [datascript.core :as d]
            [dao.stream.rpc.ws :as rpc-ws]))

(def starter-ast-datoms db/starter-ast-datoms)

(defn- datoms->tx-data
  "Convert [e a v t m] datoms to Datascript transaction data."
  [datoms]
  (for [[e a v _ m] datoms]
    (if (zero? m)
      [:db/retract e a v]
      [e a v])))

(defn- pattern-match
  "Filter raw datom vector by a 5-vector pattern [e a v t m].
   Use ? as wildcard for any element."
  [datoms pattern]
  (filter (fn [datom]
            (every? identity
                    (map (fn [p v] (or (= '? p) (= p v))) pattern datom)))
          datoms))

(defn make-handlers
  "Create a handlers map for the datom server.
   store-atom - atom containing the current datom vector (or nil for uninitialized).
   Returns {:datom/load f :datom/save f :datom/query f :datom/pattern f}"
  [store-atom]
  (let [ensure-db (fn []
                    (d/init-db (datoms->tx-data (or @store-atom starter-ast-datoms)) nil))]
    {:datom/load (fn [] @store-atom)
     :datom/save (fn [datoms] (reset! store-atom datoms))
     :datom/pattern (fn [pattern] (pattern-match (or @store-atom starter-ast-datoms) pattern))
     :datom/query (fn [query & args]
                    (apply d/q query (ensure-db) args))}))

(defn start-server
  "Start the datom WebSocket RPC server.
   store-atom - atom holding the current datoms
   port       - listening port
   opts       - optional map passed to rpc-ws/start!
   Returns the server map from rpc-ws/start!"
  ([store-atom port] (start-server store-atom port {}))
  ([store-atom port opts]
   (rpc-ws/start! (make-handlers store-atom) port opts)))
