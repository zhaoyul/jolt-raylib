(ns lesson.viewport
  "The fixed virtual canvas shared by every lesson and the real window.

   Lessons always draw at their spec's :width / :height (800x450 by default).
   F changes the real window to fullscreen, so the runtime computes a uniform
   scale and letterbox offset each frame, then maps mouse coordinates back into
   virtual pixels. Keeping this math in one small namespace lets both the frame
   loop and `lesson.gfx/mouse-pos` agree on where the game actually is.")

(defonce view
  (atom {:virtual-width 800
         :virtual-height 450
         :screen-width 800
         :screen-height 450
         :scale 1.0
         :offset-x 0.0
         :offset-y 0.0}))

(defn compute
  "Pure: fit a virtual canvas inside the real screen, preserving aspect ratio.
   The result includes the letterbox offset on both axes."
  [virtual-width virtual-height screen-width screen-height]
  (let [scale (min (/ (double screen-width) (double virtual-width))
                   (/ (double screen-height) (double virtual-height)))
        drawn-width (* virtual-width scale)
        drawn-height (* virtual-height scale)]
    {:virtual-width virtual-width
     :virtual-height virtual-height
     :screen-width screen-width
     :screen-height screen-height
     :scale scale
     :offset-x (/ (- screen-width drawn-width) 2.0)
     :offset-y (/ (- screen-height drawn-height) 2.0)}))

(defn update!
  "Recompute the view from the current raylib screen size. Called every frame,
   so F toggles take effect on the very next frame."
  [virtual-width virtual-height screen-width screen-height]
  (reset! view (compute virtual-width virtual-height
                        screen-width screen-height))
  @view)

(defn to-virtual
  "Map a physical mouse position to the virtual canvas. Outside the scaled
   rectangle the result is outside [0,width]x[0,height], which games can clamp
   or ignore as they already do for out-of-bounds input."
  [x y]
  (let [{:keys [scale offset-x offset-y]} @view]
    {:x (/ (- (double x) offset-x) scale)
     :y (/ (- (double y) offset-y) scale)}))
