(ns l18-models3d
  "Lesson 18: 3D / models showcase.

     jolt -m l18-models3d
     (require 'l18-models3d) (l18-models3d/start!) (l18-models3d/stop!)

   Gallery of 3D primitives (not the L12 2D skins). Featured scene: free
   camera (`5`) — Camera3D lives in `:setup` storage, UpdateCamera mutates
   it in place. Pause freezes the camera because `:update` is skipped.

   Homework: R resets the free camera; add another centre to `pick-cubes`
   and confirm the ray highlights it."
  (:require [jolt.ffi :as ffi]
            [lesson.draw :as draw]
            [lesson.gfx :as gfx]
            [lesson.math :as m]
            [lesson.runtime :as rt]
            [lesson.showcase :as showcase]
            [lesson.texture :as texture]
            [raylib.ffi :as rl]))

(defonce camera-storage (atom nil))
(defonce billboard-texture (atom nil))

(defn setup!
  []
  (let [cam (ffi/alloc rl/camera3d-layout)
        tex (texture/load-rgba! (texture/checker-bytes 64 64 16 rl/YELLOW rl/ORANGE)
                                64 64)]
    (draw/write-camera! cam [10.0 10.0 10.0] [0.0 0.0 0.0]
                        [0.0 1.0 0.0] 60.0 rl/CAMERA-PERSPECTIVE)
    (reset! camera-storage cam)
    (reset! billboard-texture tex)
    {:camera cam :billboard tex}))

(defn teardown!
  [_]
  (texture/unload! @billboard-texture)
  (reset! billboard-texture nil)
  (when-let [cam @camera-storage]
    (ffi/free cam)
    (reset! camera-storage nil))
  :released)

(defn- in-3d!
  [cam f]
  (rl/begin-mode-3d cam)
  (try (f) (finally (rl/end-mode-3d))))

(defn- orbit-position
  "Pure: camera position on a circle around the origin."
  [t radius height]
  [(* radius (Math/cos t)) height (* radius (Math/sin t))])

(defn- static-camera!
  [t projection]
  (let [cam @camera-storage
        [x y z] (orbit-position t 13.0 7.0)]
    (draw/write-camera! cam [x y z] [0.0 1.0 0.0] [0.0 1.0 0.0] 60.0 projection)
    cam))

(defn draw-rotating-cube!
  [{:keys [t]}]
  (let [cam (static-camera! t rl/CAMERA-PERSPECTIVE)
        angle (* t 35.0)]
    (in-3d! cam
            (fn []
              (rl/draw-grid 20 1.0 rl/LIGHTGRAY)
              (draw/draw-cube! [0.0 1.0 0.0] 2.0 2.0 2.0 rl/BLUE)
              (draw/draw-cube-wires! [0.0 1.0 0.0] 2.04 2.04 2.04 rl/DARKBLUE)
              ;; Six axis arms make the rotation easy to read.
              (doseq [[end color] [[[3.0 0.0 0.0] rl/RED]
                                   [[0.0 3.0 0.0] rl/GREEN]
                                   [[0.0 0.0 3.0] rl/BLUE]]]
                (draw/draw-line-3d! [0.0 0.0 0.0] end color))))
    (rl/draw-text (str "DrawCube / DrawCubeWires  angle " (float angle))
                  20 50 20 rl/DARKGRAY)))

(defn draw-geometric-shapes!
  [{:keys [t]}]
  (let [cam (static-camera! t rl/CAMERA-PERSPECTIVE)]
    (in-3d! cam
            (fn []
              (rl/draw-grid 20 1.0 rl/LIGHTGRAY)
              (draw/draw-cube! [-4.0 1.0 0.0] 2.0 2.0 2.0 rl/RED)
              (draw/draw-sphere! [0.0 1.0 0.0] 1.2 rl/GREEN)
              (draw/draw-sphere-ex! [0.0 3.4 0.0] 0.8 12 8 rl/YELLOW)
              (draw/draw-cylinder! [4.0 0.0 0.0] 1.0 1.2 2.0 16 rl/BLUE)
              (draw/draw-capsule! [4.0 3.0 0.0] [4.0 4.6 0.0] 0.5 8 8 rl/ORANGE)
              (draw/draw-plane! [0.0 0.0 -4.0] [6.0 3.0] rl/SKYBLUE)))
    (rl/draw-text "cube, sphere, sphere-ex, cylinder, capsule, plane"
                  20 50 18 rl/DARKGRAY)))

(defn- wire-box
  [x z color]
  (draw/draw-cube-wires! [x 1.0 z] 1.8 2.0 1.8 color))

(defn draw-box-collisions!
  [{:keys [t]}]
  (let [cam (static-camera! t rl/CAMERA-PERSPECTIVE)]
    (in-3d! cam
            (fn []
              (rl/draw-grid 20 1.0 rl/GRAY)
              (dotimes [i 12]
                (wire-box (+ -6.0 (* 1.2 i)) (* 2.0 (Math/sin (+ t i))) rl/DARKBLUE))
              (draw/draw-line-3d! [-8.0 0.1 0.0] [8.0 0.1 0.0] rl/RED)))
    (rl/draw-text "wire boxes + grid: the same collision view as 2D"
                  20 50 18 rl/DARKGRAY)))

(defn draw-orthographic!
  [{:keys [t]}]
  (let [cam (static-camera! t rl/CAMERA-ORTHOGRAPHIC)]
    (in-3d! cam
            (fn []
              (rl/draw-grid 20 1.0 rl/LIGHTGRAY)
              (dotimes [i 5]
                (let [z (- (* i 2.0) 4.0)]
                  (draw/draw-cube! [0.0 1.0 z] 1.4 1.4 1.4
                                (m/rainbow i 5.0))))))
    (rl/draw-text "orthographic: depth changes size in perspective, not here"
                  20 50 18 rl/DARKGRAY)))

(defn- update-legacy-camera!
  [state mode projection]
  (let [cam @camera-storage
        p (:params state)]
    (when-not (:ready? p)
      (draw/write-camera! cam [12.0 9.0 12.0] [0.0 1.0 0.0]
                          [0.0 1.0 0.0] 60.0 projection))
    (rl/update-camera cam (int mode))
    (assoc state :params (assoc p :ready? true))))

(defn update-free-camera!
  [state _]
  (update-legacy-camera! state rl/CAMERA-FREE rl/CAMERA-PERSPECTIVE))

(defn draw-live-camera!
  [{:keys [params]}]
  (let [cam @camera-storage]
    (in-3d! cam
            (fn []
              (rl/draw-grid 20 1.0 rl/LIGHTGRAY)
              (dotimes [i 8]
                (draw/draw-cube! [(- (* i 2.0) 7.0) 1.0 (Math/sin i)]
                                  1.2 2.0 1.2 (m/rainbow i 8.0)))))
    (rl/draw-text (str "UpdateCamera mode " (:mode params)
                       "   " (if (:free? params) "WASD/mouse" "mouse orbit"))
                  20 50 18 rl/DARKGRAY)))

(defn update-orbital-camera!
  [state _]
  (-> (update-legacy-camera! state rl/CAMERA-ORBITAL rl/CAMERA-PERSPECTIVE)
      (assoc-in [:params :free?] false)))

(defn- patch-free-params
  [state]
  (assoc-in state [:params :free?] true))

(defn update-free-with-params!
  [state dt]
  (patch-free-params (update-free-camera! state dt)))

(defn draw-billboards!
  [{:keys [t]}]
  (let [cam (static-camera! t rl/CAMERA-PERSPECTIVE)]
    (in-3d! cam
            (fn []
              (rl/draw-grid 20 1.0 rl/LIGHTGRAY)
              (when-let [tex @billboard-texture]
                (draw/draw-billboard! cam tex [0.0 2.0 0.0] 3.0 rl/WHITE))))
    (rl/draw-text "DrawBillboard: texture faces Camera3D automatically"
                  20 50 18 rl/DARKGRAY)))

(def pick-cubes
  "Unit cubes the picking ray tests. Add another centre as homework."
  [[0.0 0.5 0.0]
   [3.0 0.5 0.0]
   [-3.0 0.5 2.0]
   [1.0 0.5 -3.0]
   [4.0 1.5 2.0]])

(defn closest-hit
  "Pure: nearest {:hit? true :distance n} in `hits`, or nil."
  [hits]
  (when-let [ok (seq (filter :hit? hits))]
    (apply min-key :distance ok)))

(defn- write-bbox!
  [box [cx cy cz] r]
  (ffi/write-field box rl/bounding-box-layout [:min :x] (float (- cx r)))
  (ffi/write-field box rl/bounding-box-layout [:min :y] (float (- cy r)))
  (ffi/write-field box rl/bounding-box-layout [:min :z] (float (- cz r)))
  (ffi/write-field box rl/bounding-box-layout [:max :x] (float (+ cx r)))
  (ffi/write-field box rl/bounding-box-layout [:max :y] (float (+ cy r)))
  (ffi/write-field box rl/bounding-box-layout [:max :z] (float (+ cz r)))
  box)

(defn- ray-hits
  "GetRayCollisionBox against every pick-cube. Needs a live GL window."
  [ray]
  (ffi/with-layout [hit rl/ray-collision-layout]
    (ffi/with-layout [box rl/bounding-box-layout]
      (mapv (fn [[i center]]
              (write-bbox! box center 0.5)
              (rl/get-ray-collision-box hit ray box)
              {:i i
               :center center
               :hit? (pos? (long (ffi/read-field hit rl/ray-collision-layout :hit)))
               :distance (ffi/read-field hit rl/ray-collision-layout :distance)})
            (map-indexed vector pick-cubes)))))

(defn draw-picking!
  [{:keys [t]}]
  (let [cam (static-camera! t rl/CAMERA-PERSPECTIVE)
        {:keys [x y]} (gfx/mouse-pos)
        picked (ffi/with-layout [mouse rl/vector2-layout]
                 (ffi/write-field mouse rl/vector2-layout :x (float x))
                 (ffi/write-field mouse rl/vector2-layout :y (float y))
                 (ffi/with-layout [ray rl/ray-layout]
                   (rl/get-screen-to-world-ray ray mouse cam)
                   (closest-hit (ray-hits ray))))]
    (in-3d! cam
            (fn []
              (rl/draw-grid 20 1.0 rl/GRAY)
              (doseq [[i center] (map-indexed vector pick-cubes)]
                (let [hot? (and picked (= i (:i picked)))]
                  (draw/draw-cube! center 1.0 1.0 1.0 (if hot? rl/RED rl/SKYBLUE))
                  (draw/draw-cube-wires! center 1.04 1.04 1.04 rl/DARKBLUE)))))
    (rl/draw-text (str "GetScreenToWorldRay + GetRayCollisionBox   "
                       (if picked
                         (str "cube #" (:i picked) "  d=" (:distance picked))
                         "no hit")
                       "   mouse " (int x) "," (int y))
                  20 50 16 rl/DARKGRAY)))

(defn- voxel-height
  "Pure: a small height field from deterministic value noise."
  [x z]
  (int (* 3.0 (m/value-noise x z 4.0))))

(defn draw-voxel!
  [{:keys [t]}]
  (let [cam (static-camera! (+ 2.0 (* 0.2 t)) rl/CAMERA-PERSPECTIVE)]
    (in-3d! cam
            (fn []
              (dotimes [x 12]
                (dotimes [z 12]
                  (let [h (voxel-height x z)]
                    (draw/draw-cube! [(- (* x 1.1) 6.0) (/ h 2.0) (- (* z 1.1) 6.0)]
                                     1.0 h 1.0
                                     (m/rainbow (+ h x z) 14.0)))))))
    (rl/draw-text "DrawCube as voxels: pure height field -> 3D geometry"
                  20 50 18 rl/DARKGRAY)))

(def scenes
  [{:name "rotating cube" :source "models/models_rotating_cube"
    :params {} :draw draw-rotating-cube!}
   {:name "primitives" :source "models/models_geometric_shapes"
    :params {} :draw draw-geometric-shapes!}
   {:name "wire boxes" :source "models/models_box_collisions"
    :params {} :draw draw-box-collisions!}
   {:name "orthographic" :source "models/models_orthographic_projection"
    :params {} :draw draw-orthographic!}
   {:name "free camera" :source "core/core_3d_camera_free"
    :params {:ready? false :free? true :mode rl/CAMERA-FREE}
    :update update-free-with-params! :draw draw-live-camera!}
   {:name "orbital camera" :source "core/core_3d_camera_mode"
    :params {:ready? false :free? false :mode rl/CAMERA-ORBITAL}
    :update update-orbital-camera! :draw draw-live-camera!}
   {:name "billboard" :source "models/models_billboard_rendering"
    :params {} :draw draw-billboards!}
   {:name "3D picking" :source "core/core_3d_picking"
    :params {} :draw draw-picking!}
   {:name "voxel field" :source "models/models_basic_voxel"
    :params {} :draw draw-voxel!}])

(showcase/defshowcase :l18
  {:title "Jolt + raylib - L18 models/3D showcase"
   :background rl/RAYWHITE
   :setup setup!
   :teardown teardown!
   :footer "1-9: scene   [ ]: cycle   (pause freezes camera)"})

(comment
  (start!)
  (stop!)
  (rt/pause!)
  (showcase/select! 1)
  (rt/resume!))
