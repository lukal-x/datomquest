(ns datomquest
  (:require [dao.postgraphics.terminal :as terminal]
            [dao.postgraphics.web :as pg]
            [dao.stream :as ds]
            [dao.stream.ringbuffer]
            [dao.stream.rpc.ws :as rpc-ws]
            [dao.stream.rpc.client :as rpc-client]
            [reagent.core :as r]
            [reagent.dom :as rd]
            [yin.vm :as vm]
            [yin.vm.ast-walker :as walker]))

(defonce frame-stream
  (ds/open! {:type :ringbuffer, :capacity 4, :eviction-policy :evict-oldest}))

(defonce state (r/atom {:status :connecting}))
(defonce client-ref (atom nil))

(def server-url "ws://localhost:8087")

(defn- start-load!
  []
  (reset! state {:status :connecting})
  (-> (rpc-ws/connect! server-url {:timeout-ms 3000})
      (.then
        (fn [client]
          (reset! client-ref client)
          (-> (rpc-client/call! client :datom/load [])
              (.then
                (fn [datoms]
                  (try
                    (let [ast (vm/datoms->ast datoms)
                          vm0 (walker/create-vm)
                          vm1 (vm/eval vm0 ast)
                          result (vm/value vm1)]
                      (reset! state {:status :loaded :result result :client client})
                      (let [frame (if (and (vector? result) (every? map? result))
                                   result
                                   [{:op/kind :frame/clear :color [0 0 0 1]}
                                    {:op/kind :draw/text
                                     :text (str result)
                                     :position [20 50]
                                     :color [1 1 1 1]
                                     :font-size 20}])]
                        (terminal/put-frame! frame-stream frame)))
                    (catch :default e
                      (reset! state {:status :error
                                     :error (str "Eval error: " (.-message e))}))))))))
      (.catch
        (fn [e]
          (reset! state {:status :error
                          :error (str "Connection failed: " (.-message e))})))))

(defn main-view
  []
  (r/create-class
    {:display-name "datomquest-widget"
     :component-did-mount (fn [_] (start-load!))
     :reagent-render
     (fn []
       (let [s @state]
         (case (:status s)
           :connecting
           [:div {:style {:padding "40px" :color "#8b949e" :font-size "16px"}}
            "Connecting to datom server at " [:code server-url] "..."]
           :error
           [:div {:style {:padding "40px" :max-width "600px" :color "#ff6b6b" :font-size "14px"}}
            [:p {:style {:margin "0 0 12px" :font-weight "bold" :font-size "16px"}}
             (:error s)]
            [:p {:style {:margin "0 0 12px" :color "#b8c7e8"}}
             "Make sure the datom server is running:"]
            [:pre {:style {:background "#151b33" :padding "12px" :border-radius "8px"
                           :font-size "12px" :color "#8eb6ff" :overflow "auto"}}
             "npx shadow-cljs compile datom-server && node target/datom-server.js"]
            [:button {:on-click start-load!
                      :style {:background "#1f6feb" :color "#f1f5ff"
                              :border "none" :border-radius "8px"
                              :padding "8px 16px" :cursor "pointer"
                              :font-size "13px" :margin-top "12px"}}
             "Retry"]]
           [:div {:style {:width "100%" :height "400px"}}
            [pg/postgraphics-widget frame-stream
             :canvas-attrs {:width 320 :height 400
                            :style {:width "100%" :height "100%" :display "block"}}]])))}))

(defn ^:export datom-query!
  "Send a Datalog query to the server. Returns a promise of results.
   Example: (datom-query! '[:find ?e ?a ?v :where [?e ?a ?v]])"
  [query & args]
  (let [client @client-ref]
    (if client
      (apply rpc-client/call! client :datom/query (cons [query] args))
      (js/Promise.reject (js/Error. "Not connected")))))

(defn ^:export datom-pattern!
  "Pattern-match raw datoms on the server.
   Pattern is [e a v t m] where any element can be '? (wildcard).
   Example: (datom-pattern! '[? :yin/type :lambda ? ?])"
  [pattern]
  (if-let [client @client-ref]
    (rpc-client/call! client :datom/pattern [pattern])
    (js/Promise.reject (js/Error. "Not connected"))))

(defn ^:export datom-load!
  "Reload datoms from the server."
  []
  (if-let [client @client-ref]
    (rpc-client/call! client :datom/load [])
    (js/Promise.reject (js/Error. "Not connected"))))

(defn init
  []
  ;; Expose query functions globally for browser console access
  (set! (.-datomQuery js/window) datom-query!)
  (set! (.-datomPattern js/window) datom-pattern!)
  (set! (.-datomLoad js/window) datom-load!)
  (rd/render [main-view] (.getElementById js/document "app")))
