(ns dao.db
  (:require #?(:cljs [cljs.reader :as edn]
               :default [clojure.edn :as edn])))

(def ^:private start-eid 1025)

(defn empty-db
  "Return a new, empty DB map." [] {:eids {} :next start-eid})

(defn- allocate-eid [db]
  (let [eid (:next db)]
    [(update db :next inc) eid]))

(defn transact
  "Apply a vector of datoms `[e a v]` to the DB. Negative e's are replaced
   with a fresh, allocated eid. Returns the new db."
  [db datoms]
  (reduce
   (fn [d [e a v]]
     (let [[d eid] (if (and (int? e) (neg? e)) (allocate-eid d) [d e])
           ent {:a a :v v}]
       (assoc-in d [:eids eid] ent)))
   db
   datoms))

(defn find-eids-by-av
  "Return a sequence of eids where the stored datom matches `a` and `v`."
  [db a v]
  (->> (:eids db)
       (filter #(and (= (:a (second %)) a) (= (:v (second %)) v)))
       (map first)))

(defn- eid-for-value [db a v]
  (first (find-eids-by-av db a v)))

(def starter-ast-datoms
  [[-1024 :yin/type :application 0 1]
   [-1024 :yin/operator -1025 0 1]
   [-1024 :yin/operands [] 0 1]
   [-1025 :yin/type :lambda 0 1]
   [-1025 :yin/params [] 0 1]
   [-1025 :yin/body -1026 0 1]
   [-1026 :yin/type :literal 0 1]
   [-1026 :yin/value [{:op/kind :frame/clear :color [0.08 0.08 0.15 1]}
                      {:op/kind :draw/stroke-rect :rect [15 15 290 370] :color [0.3 0.5 0.8 0.2] :stroke-width 1}
                      {:op/kind :draw/text :text "D A T O M . W O R L D" :position [160 65] :color [1 0.85 0.3 1] :font-size 24 :align :center}
                      {:op/kind :draw/text :text "Enter the Realm of Data" :position [160 95] :color [0.6 0.7 1 0.8] :font-size 12 :align :center}
                      {:op/kind :draw/text :text "Character Name:" :position [60 150] :color [0.8 0.8 1 1] :font-size 14}
                      {:op/kind :draw/fill-rect :rect [60 165 200 24] :color [0.12 0.12 0.25 1]}
                      {:op/kind :draw/stroke-rect :rect [60 165 200 24] :color [0.3 0.5 0.8 0.5] :stroke-width 1}
                      {:op/kind :draw/text :text "Password:" :position [60 215] :color [0.8 0.8 1 1] :font-size 14}
                      {:op/kind :draw/fill-rect :rect [60 230 200 24] :color [0.12 0.12 0.25 1]}
                      {:op/kind :draw/stroke-rect :rect [60 230 200 24] :color [0.3 0.5 0.8 0.5] :stroke-width 1}
                      {:op/kind :draw/fill-rect :rect [110 285 100 32] :color [0.2 0.5 0.2 1]}
                      {:op/kind :draw/stroke-rect :rect [110 285 100 32] :color [0.4 0.8 0.4 0.4] :stroke-width 1}
                      {:op/kind :draw/text :text "Enter World" :position [160 305] :color [1 1 1 1] :font-size 14 :align :center}
                      {:op/kind :draw/text :text "v0.1.0  |  built on Datom.World" :position [160 360] :color [0.4 0.4 0.5 1] :font-size 10 :align :center}]
    0 1]])
