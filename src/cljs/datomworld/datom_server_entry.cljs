(ns datomworld.datom-server-entry
  (:require [cljs.reader :as edn]
            [datomworld.datom-server :as server]
            [dao.stream.rpc.ws :as rpc-ws]
            [dao.stream.ringbuffer]
            [dao.stream.ws]))

(defonce fs (js/require "fs"))

(defn -main
  [& _]
  (let [file-path "datom-store.edn"
        initial (if (.existsSync fs file-path)
                  (edn/read-string (.readFileSync fs file-path "utf8"))
                  server/starter-ast-datoms)
        store (atom initial)
        base-handlers (server/make-handlers store)
        handlers (-> base-handlers
                     (update :datom/save
                             (fn [save-fn]
                               (fn [datoms]
                                 (save-fn datoms)
                                 (.writeFileSync fs file-path (pr-str datoms))))))
        {:keys [stop!]} (rpc-ws/start! handlers 8087)]
    (println "Datom server listening on ws://127.0.0.1:8087")
    (println "Store:" file-path "(" (count @store) "datoms )")
    (.on js/process "SIGINT"
         (fn []
           (println "\nShutting down...")
           (stop!)
           (js/process.exit 0)))))
