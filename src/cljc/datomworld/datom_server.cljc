(ns datomworld.datom-server
  (:require [dao.db :as db]
            [dao.stream.rpc.ws :as rpc-ws]))

(def starter-ast-datoms db/starter-ast-datoms)

(defn make-handlers
  "Create a handlers map for the datom server.
   store-atom - atom containing the current datom vector (or nil for uninitialized).
   Returns {:datom/load f :datom/save f}"
  [store-atom]
  {:datom/load (fn [] (or @store-atom starter-ast-datoms))
   :datom/save (fn [datoms] (reset! store-atom datoms))})

(defn start-server
  "Start the datom WebSocket RPC server.
   store-atom - atom holding the current datoms
   port       - listening port
   opts       - optional map passed to rpc-ws/start!
   Returns the server map from rpc-ws/start!"
  ([store-atom port] (start-server store-atom port {}))
  ([store-atom port opts]
   (rpc-ws/start! (make-handlers store-atom) port opts)))
