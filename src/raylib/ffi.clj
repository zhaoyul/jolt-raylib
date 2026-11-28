(ns raylib.ffi
  "A tiny, hand-written jolt.ffi binding to the parts of raylib 6.0 we use in
  the first lessons. No JVM, no C shim: every var below is a typed call to the
  real libraylib, loaded via :jolt/native in deps.edn.

  Keep this file close to raylib.h: the binding signatures mirror C exactly.
  Ergonomic helpers (and more functions) get added as the lessons progress."
  (:require [jolt.ffi :as ffi]))

;; ---------------------------------------------------------------------------
;; Window / frame loop (rcore)
;; ---------------------------------------------------------------------------

(ffi/defcfn init-window "InitWindow" [:int :int :string] :void)
(ffi/defcfn close-window "CloseWindow" [] :void)
(ffi/defcfn window-should-close "WindowShouldClose" [] :bool)
(ffi/defcfn is-window-ready "IsWindowReady" [] :bool)
(ffi/defcfn begin-drawing "BeginDrawing" [] :void)
(ffi/defcfn end-drawing "EndDrawing" [] :void)
(ffi/defcfn set-target-fps "SetTargetFPS" [:int] :void)
(ffi/defcfn get-frame-time "GetFrameTime" [] :float)
(ffi/defcfn get-time "GetTime" [] :double)
(ffi/defcfn get-screen-width "GetScreenWidth" [] :int)
(ffi/defcfn get-screen-height "GetScreenHeight" [] :int)

;; ---------------------------------------------------------------------------
;; Input (rcore)
;; ---------------------------------------------------------------------------

;; State: true every frame while the key is held down.
(ffi/defcfn is-key-down "IsKeyDown" [:int] :bool)
;; Edge: true only on the frame the key transitions up -> down.
(ffi/defcfn is-key-pressed "IsKeyPressed" [:int] :bool)
;; Edge: true only on the frame the key transitions down -> up.
(ffi/defcfn is-key-released "IsKeyReleased" [:int] :bool)
;; OS auto-repeat: true on frames where the OS generated a repeat.
(ffi/defcfn is-key-pressed-repeat "IsKeyPressedRepeat" [:int] :bool)

;; KeyboardKey values from raylib.h
(def KEY-ESCAPE 256)
(def KEY-LEFT 263)
(def KEY-RIGHT 262)
(def KEY-UP 265)
(def KEY-DOWN 264)
(def KEY-SPACE 32)
(def KEY-R 82)
(def KEY-A 65)
(def KEY-D 68)
(def KEY-W 87)
(def KEY-S 83)
(def KEY-Q 81)
(def KEY-E 69)
(def KEY-ENTER 257)
(def KEY-P 80)
(def KEY-C 67)
(def KEY-F 70)
;; Digit row, used by the model gallery to pick a variant.
(def KEY-ONE 49)
(def KEY-TWO 50)
(def KEY-THREE 51)
(def KEY-FOUR 52)
(def KEY-SPACE-KEY KEY-SPACE)

;; Mouse buttons and wheel, used by the drawing and editor-style lessons.
(def MOUSE-LEFT 0)
(def MOUSE-RIGHT 1)
(ffi/defcfn is-mouse-button-down "IsMouseButtonDown" [:int] :bool)
(ffi/defcfn is-mouse-button-pressed "IsMouseButtonPressed" [:int] :bool)
(ffi/defcfn is-mouse-button-released "IsMouseButtonReleased" [:int] :bool)
(ffi/defcfn get-mouse-position "GetMousePosition"
  [] [:by-value [:struct [[:x :float] [:y :float]]]])
(ffi/defcfn get-mouse-wheel-move "GetMouseWheelMove" [] :float)

;; Window state: the fullscreen / resize / title topics.
(ffi/defcfn toggle-fullscreen "ToggleFullscreen" [] :void)
(ffi/defcfn set-window-size "SetWindowSize" [:int :int] :void)
(ffi/defcfn set-window-title "SetWindowTitle" [:string] :void)
(ffi/defcfn get-fps "GetFPS" [] :int)
;; Save the current framebuffer as a PNG (no window required after drawing).
(ffi/defcfn take-screenshot "TakeScreenshot" [:string] :void)

;; ---------------------------------------------------------------------------
;; Drawing (rshapes, rtext)
;; ---------------------------------------------------------------------------

(ffi/defcfn clear-background "ClearBackground" [:uint] :void)
(ffi/defcfn draw-rectangle "DrawRectangle" [:int :int :int :int :uint] :void)
(ffi/defcfn draw-circle "DrawCircle" [:int :int :float :uint] :void)
(ffi/defcfn draw-text "DrawText" [:string :int :int :int :uint] :void)
;; Width in pixels of `text` at `font-size`; used for centering labels.
(ffi/defcfn measure-text "MeasureText" [:string :int] :int)

;; More 2D primitives: lines for grids, outlines for selection boxes, and
;; polygons/triangles for the tanks and bird.
(ffi/defcfn draw-line "DrawLine" [:int :int :int :int :uint] :void)
(ffi/defcfn draw-line-ex "DrawLineEx"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :float :uint] :void)
(ffi/defcfn draw-rectangle-lines "DrawRectangleLines" [:int :int :int :int :uint] :void)
;; Rotated rectangle: rec + origin (relative to rec's top-left) + degrees + tint.
(ffi/defcfn draw-rectangle-pro "DrawRectanglePro"
  [[:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :float :uint] :void)
;; Rounded rectangle: rec + roundness (0..1) + segments + tint.
(ffi/defcfn draw-rectangle-rounded "DrawRectangleRounded"
  [[:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   :float :int :uint] :void)
(ffi/defcfn draw-circle-lines "DrawCircleLines" [:int :int :float :uint] :void)
;; Ring: centre + inner/outer radii + start/end degrees + segments + tint.
(ffi/defcfn draw-ring "DrawRing"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   :float :float :float :float :int :uint] :void)
(ffi/defcfn draw-circle-sector "DrawCircleSector"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   :float :float :float :int :uint] :void)
;; Ellipses give the gull a body that is not just a circle.
(ffi/defcfn draw-ellipse "DrawEllipse" [:float :float :float :float :uint] :void)
(ffi/defcfn draw-ellipse-lines "DrawEllipseLines"
  [:float :float :float :float :uint] :void)
(ffi/defcfn draw-triangle "DrawTriangle"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :uint] :void)
(ffi/defcfn draw-poly "DrawPoly"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   :int :float :float :uint] :void)

;; Axis-aligned collision at the C boundary, useful for bullets / pickups.
(ffi/defcfn check-collision-recs "CheckCollisionRecs"
  [[:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]]
  :bool)

;; ---------------------------------------------------------------------------
;; Camera2D (rcamera) - structs by value
;;
;; raylib.h:
;;   typedef struct Vector2 { float x; float y; } Vector2;
;;   typedef struct Camera2D {
;;     Vector2 offset;     // displacement from target, in screen pixels
;;     Vector2 target;     // world point the camera looks at
;;     float rotation;     // degrees
;;     float zoom;         // 1.0 = normal
;;   } Camera2D;           // 24 bytes
;;
;; Jolt reads layout descriptors at macro-expansion time, so the same literal
;; appears in `ffi/layout` and in the by-value signature below. An argument of
;; type [:by-value ...] is a pointer to storage we own.
;; ---------------------------------------------------------------------------

(def camera2d-layout
  (ffi/layout [:struct [[:offset [:struct [[:x :float] [:y :float]]]]
                        [:target [:struct [[:x :float] [:y :float]]]]
                        [:rotation :float]
                        [:zoom :float]]]))

;; BeginMode2D takes Camera2D by value (24 bytes, so part of it travels on the
;; stack). Jolt's bundled Chez places those arguments correctly:
;; (ffi/stack-args-correct?) => true on this build.
(ffi/defcfn begin-mode-2d "BeginMode2D"
  [[:by-value [:struct [[:offset [:struct [[:x :float] [:y :float]]]]
                        [:target [:struct [[:x :float] [:y :float]]]]
                        [:rotation :float]
                        [:zoom :float]]]]] :void)
(ffi/defcfn end-mode-2d "EndMode2D" [] :void)
;; Grid lines are drawn in world space; spacing is a C float.
(ffi/defcfn draw-grid "DrawGrid" [:int :float] :void)

;; ---------------------------------------------------------------------------
;; Textures (rtextures + rlgl)
;;
;; raylib.h:
;;   typedef struct Texture { unsigned int id; int width; int height;
;;                            int mipmaps; int format; } Texture2D;   ; 20 bytes
;;
;; LoadTextureFromImage returns that struct by value. We avoid a 20-byte
;; aggregate return by uploading pixels with rlgl's scalar rlLoadTexture and
;; building the descriptor ourselves. DrawTextureRec does take three structs
;; by value (texture, source rectangle, position), which Jolt handles.
;; ---------------------------------------------------------------------------

(def texture-layout
  (ffi/layout [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]))
(def vector2-layout
  (ffi/layout [:struct [[:x :float] [:y :float]]]))
(def rectangle-layout
  (ffi/layout [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]))

;; rlgl.h: RL_PIXELFORMAT_UNCOMPRESSED_R8G8B8A8 = 7 (32 bpp, RGBA bytes).
(def PIXELFORMAT-R8G8B8A8 7)

;; Pointer to RGBA bytes, width, height, pixel format, mipmap count -> GL id.
(ffi/defcfn rl-load-texture "rlLoadTexture" [:pointer :int :int :int :int] :uint)
;; UnloadTexture(id) is just rlUnloadTexture(id) in raylib 6.0, so use the scalar.
(ffi/defcfn rl-unload-texture "rlUnloadTexture" [:uint] :void)

(ffi/defcfn draw-texture-rec "DrawTextureRec"
  [[:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :uint] :void)
;; Whole texture at integer screen coordinates, no source rectangle.
(ffi/defcfn draw-texture "DrawTexture"
  [[:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]
   :int :int :uint] :void)

;; Render-to-texture: lessons draw into a fixed-size RenderTexture2D and the
;; runtime stretches that texture onto the real window. raylib.h:
;;   typedef struct RenderTexture2D {
;;       unsigned int id;
;;       Texture2D texture;   // colour attachment
;;       Texture2D depth;     // depth attachment
;;   } RenderTexture2D;       // 44 bytes
;;
;; LoadRenderTexture returns the struct by value, so Jolt wants a destination
;; pointer as the first argument; Unload/BeginTextureMode take it by value.
(def render-texture-layout
  (ffi/layout [:struct [[:id :uint]
                        [:texture [:struct [[:id :uint] [:width :int]
                                            [:height :int] [:mipmaps :int]
                                            [:format :int]]]]
                        [:depth [:struct [[:id :uint] [:width :int]
                                          [:height :int] [:mipmaps :int]
                                          [:format :int]]]]]]))

(ffi/defcfn load-render-texture "LoadRenderTexture" [:int :int]
  [:by-value [:struct [[:id :uint]
                       [:texture [:struct [[:id :uint] [:width :int]
                                           [:height :int] [:mipmaps :int]
                                           [:format :int]]]]
                       [:depth [:struct [[:id :uint] [:width :int]
                                         [:height :int] [:mipmaps :int]
                                         [:format :int]]]]]]])
(ffi/defcfn unload-render-texture "UnloadRenderTexture"
  [[:by-value [:struct [[:id :uint]
                        [:texture [:struct [[:id :uint] [:width :int]
                                            [:height :int] [:mipmaps :int]
                                            [:format :int]]]]
                        [:depth [:struct [[:id :uint] [:width :int]
                                          [:height :int] [:mipmaps :int]
                                          [:format :int]]]]]]]] :void)
(ffi/defcfn begin-texture-mode "BeginTextureMode"
  [[:by-value [:struct [[:id :uint]
                        [:texture [:struct [[:id :uint] [:width :int]
                                            [:height :int] [:mipmaps :int]
                                            [:format :int]]]]
                        [:depth [:struct [[:id :uint] [:width :int]
                                          [:height :int] [:mipmaps :int]
                                          [:format :int]]]]]]]] :void)
(ffi/defcfn end-texture-mode "EndTextureMode" [] :void)

;; DrawTexturePro is the only DrawTexture* call that scales. Source/dest are
;; Rectangles, origin is a Vector2, rotation is a C float, tint a packed Color.
(ffi/defcfn draw-texture-pro "DrawTexturePro"
  [[:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :float :uint] :void)

;; ---------------------------------------------------------------------------
;; Audio (raudio)
;;
;; Wave is 24 bytes, Sound and AudioStream are 32 bytes. LoadSoundFromWave and
;; LoadAudioStream return structs by value: Jolt writes the result into a
;; destination pointer we supply as the first Jolt argument. AudioCallback is
;; `void (*)(void *buffer, unsigned int frames)`, bound as a :pointer and set
;; to a :collect-safe ffi/callback from the lesson (raylib calls it on the
;; audio thread).
;; ---------------------------------------------------------------------------

(def wave-layout
  (ffi/layout [:struct [[:frame-count :uint] [:sample-rate :uint]
                        [:sample-size :uint] [:channels :uint] [:data :pointer]]]))
(def sound-layout
  (ffi/layout [:struct [[:buffer :pointer] [:processor :pointer]
                        [:sample-rate :uint] [:sample-size :uint] [:channels :uint]
                        [:frame-count :uint]]]))
(def audio-stream-layout
  (ffi/layout [:struct [[:buffer :pointer] [:processor :pointer]
                        [:sample-rate :uint] [:sample-size :uint] [:channels :uint]]]))

(ffi/defcfn init-audio-device "InitAudioDevice" [] :void)
(ffi/defcfn close-audio-device "CloseAudioDevice" [] :void)
(ffi/defcfn is-audio-device-ready "IsAudioDeviceReady" [] :bool)

(ffi/defcfn load-sound-from-wave "LoadSoundFromWave"
  [[:by-value [:struct [[:frame-count :uint] [:sample-rate :uint]
                        [:sample-size :uint] [:channels :uint] [:data :pointer]]]]]
  [:by-value [:struct [[:buffer :pointer] [:processor :pointer]
                       [:sample-rate :uint] [:sample-size :uint] [:channels :uint]
                       [:frame-count :uint]]]])
(ffi/defcfn play-sound "PlaySound"
  [[:by-value [:struct [[:buffer :pointer] [:processor :pointer]
                        [:sample-rate :uint] [:sample-size :uint] [:channels :uint]
                        [:frame-count :uint]]]]] :void)
(ffi/defcfn unload-sound "UnloadSound"
  [[:by-value [:struct [[:buffer :pointer] [:processor :pointer]
                        [:sample-rate :uint] [:sample-size :uint] [:channels :uint]
                        [:frame-count :uint]]]]] :void)

(ffi/defcfn load-audio-stream "LoadAudioStream" [:uint :uint :uint]
  [:by-value [:struct [[:buffer :pointer] [:processor :pointer]
                       [:sample-rate :uint] [:sample-size :uint] [:channels :uint]]]])
(ffi/defcfn set-audio-stream-callback "SetAudioStreamCallback"
  [[:by-value [:struct [[:buffer :pointer] [:processor :pointer]
                        [:sample-rate :uint] [:sample-size :uint] [:channels :uint]]]]
   :pointer] :void)
(ffi/defcfn play-audio-stream "PlayAudioStream"
  [[:by-value [:struct [[:buffer :pointer] [:processor :pointer]
                        [:sample-rate :uint] [:sample-size :uint] [:channels :uint]]]]] :void)
(ffi/defcfn stop-audio-stream "StopAudioStream"
  [[:by-value [:struct [[:buffer :pointer] [:processor :pointer]
                        [:sample-rate :uint] [:sample-size :uint] [:channels :uint]]]]] :void)
(ffi/defcfn unload-audio-stream "UnloadAudioStream"
  [[:by-value [:struct [[:buffer :pointer] [:processor :pointer]
                        [:sample-rate :uint] [:sample-size :uint] [:channels :uint]]]]] :void)

;; ---------------------------------------------------------------------------
;; Colors
;;
;; raylib's Color is {u8 r, u8 g, u8 b, u8 a}: 4 bytes in one register.
;; On x86-64 / aarch64 that is ABI-identical to a uint32, so we pack it
;; ourselves instead of passing a struct. This is the same trick the
;; raylib-jlt library uses.
;; ---------------------------------------------------------------------------

(defn rgba
  "Pack r,g,b,a into the little-endian uint32 raylib sees as a Color."
  [r g b a]
  (bit-or (int r)
          (bit-shift-left (int g) 8)
          (bit-shift-left (int b) 16)
          (bit-shift-left (int a) 24)))

(def RAYWHITE (rgba 245 245 245 255))
(def WHITE    (rgba 255 255 255 255))
(def BLACK    (rgba 0 0 0 255))
(def DARKGRAY (rgba 80 80 80 255))
(def GRAY     (rgba 130 130 130 255))
(def RED      (rgba 230 41 55 255))
(def GREEN    (rgba 0 228 48 255))
(def BLUE     (rgba 0 121 241 255))
(def SKYBLUE  (rgba 102 191 255 255))
(def YELLOW   (rgba 253 249 0 255))
(def ORANGE   (rgba 255 161 0 255))
(def MAGENTA  (rgba 255 0 255 255))
(def CYAN     (rgba 0 255 255 255))
(def BLANK    (rgba 0 0 0 0))
