(ns raylib.ffi
  "Hand-written jolt.ffi bindings to the raylib 6.0 C ABI used by the lessons.
  No JVM, no C shim: every var below is a typed call to libraylib, loaded via
  :jolt/native in deps.edn.

  Keep this file close to raylib.h: signatures mirror C. Ergonomic wrappers
  belong in lesson.*, not here. To add a function, copy a nearby defcfn,
  then run `bb scripts/check_ffi.bb` (see README intern section)."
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
(ffi/defcfn draw-pixel "DrawPixel" [:int :int :uint] :void)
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
;; LoadTexture returns Texture2D by value (20 bytes); dest pointer is Jolt's
;; first argument. Procedural pixels still go through rlgl's scalar
;; rlLoadTexture so L05 does not need a file.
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
(ffi/defcfn load-texture "LoadTexture" [:string]
  [:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn unload-texture "UnloadTexture"
  [[:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]] :void)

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
;; Wave is 24 bytes, AudioStream is 32 bytes and Sound is 40 bytes
;; (AudioStream + frameCount) in raylib 6.0. LoadSoundFromWave and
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
  ;; raylib 6.0: Sound { AudioStream stream; unsigned int frameCount; }
  (ffi/layout [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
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
  [:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                         [:sample-rate :uint] [:sample-size :uint]
                                         [:channels :uint]]]]
                       [:frame-count :uint]]]])
(ffi/defcfn play-sound "PlaySound"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
                       [:frame-count :uint]]]]] :void)
(ffi/defcfn unload-sound "UnloadSound"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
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

;; The mixed processor receives the final stereo mix. Its pointer is stored
;; globally by raylib, so keep the same callback alive until it is detached.
(ffi/defcfn attach-audio-mixed-processor "AttachAudioMixedProcessor" [:pointer] :void)
(ffi/defcfn detach-audio-mixed-processor "DetachAudioMixedProcessor" [:pointer] :void)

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
(def LIGHTGRAY (rgba 200 200 200 255))
(def RED      (rgba 230 41 55 255))
(def GREEN    (rgba 0 228 48 255))
(def BLUE     (rgba 0 121 241 255))
(def SKYBLUE  (rgba 102 191 255 255))
(def YELLOW   (rgba 253 249 0 255))
(def ORANGE   (rgba 255 161 0 255))
(def MAGENTA  (rgba 255 0 255 255))
(def PURPLE   (rgba 155 89 182 255))
(def DARKBLUE (rgba 0 38 165 255))
(def DARKGREEN (rgba 0 117 44 255))
(def DARKPURPLE (rgba 77 22 77 255))
(def DARKRED  (rgba 127 18 14 255))
(def CYAN     (rgba 0 255 255 255))
(def BLANK    (rgba 0 0 0 0))

;; ---------------------------------------------------------------------------
;; Extended catalogue bindings
;;
;; Everything below follows the same rule as above: signature mirrors raylib.h
;; exactly, ergonomic wrapping lives in `lesson.*`. The demos need far more of
;; the C surface than the first lessons did, so these are grouped by module.
;; Struct layouts are repeated as literals in the by-value signatures because
;; jolt.ffi reads descriptors at macro-expansion time.
;; ---------------------------------------------------------------------------

;; --- enum constants used by the demos --------------------------------------

(def BLEND-ALPHA 0)
(def BLEND-ADDITIVE 1)
(def BLEND-MULTIPLIED 2)
(def BLEND-SUBTRACT-COLORS 4)
(def BLEND-ALPHA-PREMULTIPLY 5)
(def CAMERA-PERSPECTIVE 0)
(def CAMERA-ORTHOGRAPHIC 1)
(def TEXTURE-FILTER-POINT 0)
(def TEXTURE-FILTER-LINEAR 1)
(def TEXTURE-WRAP-REPEAT 0)
(def TEXTURE-WRAP-CLAMP 1)
(def SHADER-UNIFORM-FLOAT 0)
(def SHADER-UNIFORM-VEC2 1)
(def SHADER-UNIFORM-VEC3 2)
(def SHADER-UNIFORM-VEC4 3)
(def SHADER-UNIFORM-INT 4)
(def GESTURE-TAP 1)
(def GESTURE-NONE 0)
(def MOUSE-CURSOR-DEFAULT 0)
(def FLAG-WINDOW-RESIZABLE 4)
(def FLAG-WINDOW-HIGHDPI 8192)
(def FLAG-WINDOW-ALWAYS-RUN 256)
(def CAMERA-CUSTOM 0)
(def CAMERA-FREE 1)
(def CAMERA-ORBITAL 2)
(def CAMERA-FIRST-PERSON 3)
(def CAMERA-THIRD-PERSON 4)

;; More keys, for the showcase scene pickers and text input.
(def KEY-Z 90)
(def KEY-X 88)
(def KEY-TAB 258)
(def KEY-BACKSPACE 259)
(def KEY-NINE 57)
(def KEY-ZERO 48)
(def KEY-MINUS 45)
(def KEY-EQUAL 61)
(def KEY-N 78)
(def KEY-H 72)
(def KEY-I 73)
(def KEY-J 74)
(def KEY-K 75)
(def KEY-L 76)
(def KEY-U 85)
(def KEY-O 79)
(def KEY-B 66)
(def KEY-M 77)
(def KEY-G 71)
(def KEY-T 84)
(def KEY-Y 89)
(def KEY-V 86)
(def KEY-LBRACKET 91)
(def KEY-RBRACKET 93)

;; --- core / input / window --------------------------------------------------

(ffi/defcfn set-random-seed "SetRandomSeed" [:uint] :void)
(ffi/defcfn get-random-value "GetRandomValue" [:int :int] :int)
(ffi/defcfn get-key-pressed "GetKeyPressed" [] :int)
(ffi/defcfn get-char-pressed "GetCharPressed" [] :int)
(ffi/defcfn get-mouse-delta "GetMouseDelta"
  [] [:by-value [:struct [[:x :float] [:y :float]]]])
(ffi/defcfn get-touch-point-count "GetTouchPointCount" [] :int)
(ffi/defcfn get-gesture-detected "GetGestureDetected" [] :int)
(ffi/defcfn get-gesture-hold-duration "GetGestureHoldDuration" [] :float)
(ffi/defcfn is-gamepad-available "IsGamepadAvailable" [:int] :bool)
(ffi/defcfn is-gamepad-button-down "IsGamepadButtonDown" [:int :int] :bool)
(ffi/defcfn get-gamepad-axis-movement "GetGamepadAxisMovement" [:int :int] :float)
(ffi/defcfn get-monitor-count "GetMonitorCount" [] :int)
(ffi/defcfn get-current-monitor "GetCurrentMonitor" [] :int)
(ffi/defcfn get-monitor-width "GetMonitorWidth" [:int] :int)
(ffi/defcfn get-monitor-height "GetMonitorHeight" [:int] :int)
(ffi/defcfn set-window-state "SetWindowState" [:uint] :void)
(ffi/defcfn is-window-state "IsWindowState" [:uint] :bool)
(ffi/defcfn set-mouse-cursor "SetMouseCursor" [:int] :void)
(ffi/defcfn get-render-width "GetRenderWidth" [] :int)
(ffi/defcfn get-render-height "GetRenderHeight" [] :int)
(ffi/defcfn file-exists "FileExists" [:string] :bool)
(ffi/defcfn load-file-text "LoadFileText" [:string] :string)
(ffi/defcfn unload-file-text "UnloadFileText" [:string] :void)
(ffi/defcfn set-clipboard-text "SetClipboardText" [:string] :void)
(ffi/defcfn get-clipboard-text "GetClipboardText" [] :string)

;; --- drawing modes ----------------------------------------------------------

(ffi/defcfn begin-blend-mode "BeginBlendMode" [:int] :void)
(ffi/defcfn end-blend-mode "EndBlendMode" [] :void)
(ffi/defcfn begin-scissor-mode "BeginScissorMode" [:int :int :int :int] :void)
(ffi/defcfn end-scissor-mode "EndScissorMode" [] :void)
(ffi/defcfn begin-shader-mode "BeginShaderMode"
  [[:by-value [:struct [[:id :uint] [:locs :pointer]]]]] :void)
(ffi/defcfn end-shader-mode "EndShaderMode" [] :void)

;; --- more 2D shapes ---------------------------------------------------------

(ffi/defcfn draw-rectangle-rec "DrawRectangleRec"
  [[:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   :uint] :void)
(ffi/defcfn draw-rectangle-gradient-v "DrawRectangleGradientV"
  [:int :int :int :int :uint :uint] :void)
(ffi/defcfn draw-rectangle-gradient-h "DrawRectangleGradientH"
  [:int :int :int :int :uint :uint] :void)
(ffi/defcfn draw-rectangle-gradient-ex "DrawRectangleGradientEx"
  [[:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   :uint :uint :uint :uint] :void)
(ffi/defcfn draw-rectangle-lines-ex "DrawRectangleLinesEx"
  [[:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   :float :uint] :void)
(ffi/defcfn draw-rectangle-rounded-lines "DrawRectangleRoundedLines"
  [[:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   :float :int :uint] :void)
(ffi/defcfn draw-circle-gradient "DrawCircleGradient"
  [[:by-value [:struct [[:x :float] [:y :float]]]] :float :uint :uint] :void)
(ffi/defcfn draw-circle-sector-lines "DrawCircleSectorLines"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   :float :float :float :int :uint] :void)
(ffi/defcfn draw-circle-v "DrawCircleV"
  [[:by-value [:struct [[:x :float] [:y :float]]]] :float :uint] :void)
(ffi/defcfn draw-circle-lines-v "DrawCircleLinesV"
  [[:by-value [:struct [[:x :float] [:y :float]]]] :float :uint] :void)
(ffi/defcfn draw-ellipse-v "DrawEllipseV"
  [[:by-value [:struct [[:x :float] [:y :float]]]] :float :float :uint] :void)
(ffi/defcfn draw-ellipse-lines-v "DrawEllipseLinesV"
  [[:by-value [:struct [[:x :float] [:y :float]]]] :float :float :uint] :void)
(ffi/defcfn draw-ring-lines "DrawRingLines"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   :float :float :float :float :int :uint] :void)
(ffi/defcfn draw-triangle-lines "DrawTriangleLines"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :uint] :void)
(ffi/defcfn draw-poly-lines "DrawPolyLines"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   :int :float :float :uint] :void)
(ffi/defcfn draw-poly-lines-ex "DrawPolyLinesEx"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   :int :float :float :float :uint] :void)
(ffi/defcfn draw-line-strip "DrawLineStrip" [:pointer :int :uint] :void)
(ffi/defcfn draw-line-bezier "DrawLineBezier"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :float :uint] :void)
(ffi/defcfn draw-line-dashed "DrawLineDashed"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :int :int :uint] :void)
(ffi/defcfn draw-spline-linear "DrawSplineLinear" [:pointer :int :float :uint] :void)
(ffi/defcfn draw-spline-basis "DrawSplineBasis" [:pointer :int :float :uint] :void)
(ffi/defcfn draw-spline-catmull-rom "DrawSplineCatmullRom"
  [:pointer :int :float :uint] :void)
(ffi/defcfn draw-spline-bezier-quadratic "DrawSplineBezierQuadratic"
  [:pointer :int :float :uint] :void)
(ffi/defcfn draw-spline-bezier-cubic "DrawSplineBezierCubic"
  [:pointer :int :float :uint] :void)
(ffi/defcfn draw-spline-segment-catmull-rom "DrawSplineSegmentCatmullRom"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :float :uint] :void)
(ffi/defcfn draw-spline-segment-bezier-cubic "DrawSplineSegmentBezierCubic"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :float :uint] :void)

(ffi/defcfn check-collision-circles "CheckCollisionCircles"
  [[:by-value [:struct [[:x :float] [:y :float]]]] :float
   [:by-value [:struct [[:x :float] [:y :float]]]] :float] :bool)
(ffi/defcfn check-collision-circle-rec "CheckCollisionCircleRec"
  [[:by-value [:struct [[:x :float] [:y :float]]]] :float
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]]
  :bool)
(ffi/defcfn check-collision-point-rec "CheckCollisionPointRec"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]]
  :bool)
(ffi/defcfn check-collision-point-circle "CheckCollisionPointCircle"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]] :float] :bool)
(ffi/defcfn check-collision-point-triangle "CheckCollisionPointTriangle"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]] :bool)

;; --- text -------------------------------------------------------------------

(def font-layout
  (ffi/layout [:struct [[:base-size :int] [:glyph-count :int] [:glyph-padding :int]
                        [:texture [:struct [[:id :uint] [:width :int] [:height :int]
                                            [:mipmaps :int] [:format :int]]]]
                        [:recs :pointer] [:glyphs :pointer]]]))

(ffi/defcfn draw-text-ex "DrawTextEx"
  [[:by-value [:struct [[:base-size :int] [:glyph-count :int] [:glyph-padding :int]
                        [:texture [:struct [[:id :uint] [:width :int] [:height :int]
                                            [:mipmaps :int] [:format :int]]]]
                        [:recs :pointer] [:glyphs :pointer]]]]
   :string
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :float :float :uint] :void)
(ffi/defcfn draw-text-pro "DrawTextPro"
  [[:by-value [:struct [[:base-size :int] [:glyph-count :int] [:glyph-padding :int]
                        [:texture [:struct [[:id :uint] [:width :int] [:height :int]
                                            [:mipmaps :int] [:format :int]]]]
                        [:recs :pointer] [:glyphs :pointer]]]]
   :string
   [:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :float :float :float :uint] :void)
(ffi/defcfn measure-text-ex "MeasureTextEx"
  [[:by-value [:struct [[:base-size :int] [:glyph-count :int] [:glyph-padding :int]
                        [:texture [:struct [[:id :uint] [:width :int] [:height :int]
                                            [:mipmaps :int] [:format :int]]]]
                        [:recs :pointer] [:glyphs :pointer]]]]
   :string :float :float]
  [:by-value [:struct [[:x :float] [:y :float]]]])
(ffi/defcfn set-text-line-spacing "SetTextLineSpacing" [:int] :void)
(ffi/defcfn get-font-default "GetFontDefault"
  [] [:by-value [:struct [[:base-size :int] [:glyph-count :int] [:glyph-padding :int]
                          [:texture [:struct [[:id :uint] [:width :int] [:height :int]
                                              [:mipmaps :int] [:format :int]]]]
                          [:recs :pointer] [:glyphs :pointer]]]])
(ffi/defcfn load-font "LoadFont" [:string]
  [:by-value [:struct [[:base-size :int] [:glyph-count :int] [:glyph-padding :int]
                       [:texture [:struct [[:id :uint] [:width :int] [:height :int]
                                           [:mipmaps :int] [:format :int]]]]
                       [:recs :pointer] [:glyphs :pointer]]]])
(ffi/defcfn unload-font "UnloadFont"
  [[:by-value [:struct [[:base-size :int] [:glyph-count :int] [:glyph-padding :int]
                        [:texture [:struct [[:id :uint] [:width :int] [:height :int]
                                            [:mipmaps :int] [:format :int]]]]
                        [:recs :pointer] [:glyphs :pointer]]]]] :void)
(ffi/defcfn is-font-valid "IsFontValid"
  [[:by-value [:struct [[:base-size :int] [:glyph-count :int] [:glyph-padding :int]
                        [:texture [:struct [[:id :uint] [:width :int] [:height :int]
                                            [:mipmaps :int] [:format :int]]]]
                        [:recs :pointer] [:glyphs :pointer]]]]] :bool)

;; --- images and texture settings -------------------------------------------

(def image-layout
  (ffi/layout [:struct [[:data :pointer] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]))

(ffi/defcfn gen-image-color "GenImageColor" [:int :int :uint]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn gen-image-gradient-linear "GenImageGradientLinear"
  [:int :int :int :uint :uint]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn gen-image-gradient-radial "GenImageGradientRadial"
  [:int :int :float :uint :uint]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn gen-image-checked "GenImageChecked"
  [:int :int :int :int :uint :uint]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn gen-image-white-noise "GenImageWhiteNoise" [:int :int :float]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn gen-image-perlin-noise "GenImagePerlinNoise"
  [:int :int :int :int :float]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn gen-image-cellular "GenImageCellular" [:int :int :int]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn gen-image-text "GenImageText" [:int :int :string]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn image-copy "ImageCopy"
  [[:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]]
  [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                       [:mipmaps :int] [:format :int]]]])
(ffi/defcfn unload-image "UnloadImage"
  [[:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]] :void)
(ffi/defcfn is-image-valid "IsImageValid"
  [[:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]] :bool)
;; Mutating Image* functions take the same storage pointer we allocated.
(ffi/defcfn image-crop "ImageCrop"
  [:pointer [:by-value [:struct [[:x :float] [:y :float]
                                  [:width :float] [:height :float]]]]] :void)
(ffi/defcfn image-resize "ImageResize" [:pointer :int :int] :void)
(ffi/defcfn image-resize-nn "ImageResizeNN" [:pointer :int :int] :void)
(ffi/defcfn image-flip-vertical "ImageFlipVertical" [:pointer] :void)
(ffi/defcfn image-flip-horizontal "ImageFlipHorizontal" [:pointer] :void)
(ffi/defcfn image-rotate "ImageRotate" [:pointer :int] :void)
(ffi/defcfn image-blur-gaussian "ImageBlurGaussian" [:pointer :int] :void)
(ffi/defcfn image-color-invert "ImageColorInvert" [:pointer] :void)
(ffi/defcfn image-color-grayscale "ImageColorGrayscale" [:pointer] :void)
(ffi/defcfn image-color-tint "ImageColorTint" [:pointer :uint] :void)
(ffi/defcfn image-color-contrast "ImageColorContrast" [:pointer :float] :void)
(ffi/defcfn image-color-brightness "ImageColorBrightness" [:pointer :int] :void)
(ffi/defcfn image-alpha-mask "ImageAlphaMask"
  [:pointer [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                                  [:mipmaps :int] [:format :int]]]]] :void)
(ffi/defcfn image-clear-background "ImageClearBackground" [:pointer :uint] :void)
(ffi/defcfn image-draw-circle "ImageDrawCircle" [:pointer :int :int :int :uint] :void)
(ffi/defcfn image-draw-rectangle "ImageDrawRectangle"
  [:pointer :int :int :int :int :uint] :void)
(ffi/defcfn image-draw-line "ImageDrawLine"
  [:pointer :int :int :int :int :uint] :void)
(ffi/defcfn image-draw-text "ImageDrawText" [:pointer :string :int :int :int :uint] :void)
(ffi/defcfn image-draw "ImageDraw"
  [:pointer
   [:by-value [:struct [[:data :pointer] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   :uint] :void)

(ffi/defcfn set-texture-filter "SetTextureFilter"
  [[:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]] :int] :void)
(ffi/defcfn set-texture-wrap "SetTextureWrap"
  [[:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]] :int] :void)
(ffi/defcfn is-texture-valid "IsTextureValid"
  [[:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]] :bool)
(ffi/defcfn gen-texture-mipmaps "GenTextureMipmaps" [:pointer] :void)

;; --- 3D ---------------------------------------------------------------------

(def vector3-layout
  (ffi/layout [:struct [[:x :float] [:y :float] [:z :float]]]))
;; raylib 6.0 dropped near/far from Camera3D: position/target/up/fovy/projection.
(def camera3d-layout
  (ffi/layout [:struct [[:position [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:target [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:up [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:fovy :float]
                        [:projection :int]]]))

(ffi/defcfn begin-mode-3d "BeginMode3D"
  [[:by-value [:struct [[:position [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:target [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:up [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:fovy :float]
                        [:projection :int]]]]] :void)
(ffi/defcfn end-mode-3d "EndMode3D" [] :void)
(ffi/defcfn update-camera "UpdateCamera" [:pointer :int] :void)

(def ray-layout
  (ffi/layout [:struct [[:position [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:direction [:struct [[:x :float] [:y :float] [:z :float]]]]]]))
(def bounding-box-layout
  (ffi/layout [:struct [[:min [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:max [:struct [[:x :float] [:y :float] [:z :float]]]]]]))
;; C `bool hit` is 1 byte + 3 pad; first word stored as :uint so :distance
;; stays 4-byte aligned. Non-zero means the ray hit.
(def ray-collision-layout
  (ffi/layout [:struct [[:hit :uint]
                        [:distance :float]
                        [:point [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:normal [:struct [[:x :float] [:y :float] [:z :float]]]]]]))

(ffi/defcfn get-screen-to-world-ray "GetScreenToWorldRay"
  [[:by-value [:struct [[:x :float] [:y :float]]]]
   [:by-value [:struct [[:position [:struct [[:x :float] [:y :float] [:z :float]]]] [:target [:struct [[:x :float] [:y :float] [:z :float]]]] [:up [:struct [[:x :float] [:y :float] [:z :float]]]] [:fovy :float] [:projection :int]]]]]
  [:by-value [:struct [[:position [:struct [[:x :float] [:y :float] [:z :float]]]] [:direction [:struct [[:x :float] [:y :float] [:z :float]]]]]]])
(ffi/defcfn get-ray-collision-box "GetRayCollisionBox"
  [[:by-value [:struct [[:position [:struct [[:x :float] [:y :float] [:z :float]]]] [:direction [:struct [[:x :float] [:y :float] [:z :float]]]]]]]
   [:by-value [:struct [[:min [:struct [[:x :float] [:y :float] [:z :float]]]] [:max [:struct [[:x :float] [:y :float] [:z :float]]]]]]]]
  [:by-value [:struct [[:hit :uint] [:distance :float] [:point [:struct [[:x :float] [:y :float] [:z :float]]]] [:normal [:struct [[:x :float] [:y :float] [:z :float]]]]]]])

(ffi/defcfn draw-cube "DrawCube"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :float :float :float :uint] :void)
(ffi/defcfn draw-cube-v "DrawCubeV"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :uint] :void)
(ffi/defcfn draw-cube-wires "DrawCubeWires"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :float :float :float :uint] :void)
(ffi/defcfn draw-sphere "DrawSphere"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]] :float :uint] :void)
(ffi/defcfn draw-sphere-ex "DrawSphereEx"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :float :int :int :uint] :void)
(ffi/defcfn draw-sphere-wires "DrawSphereWires"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :float :int :int :uint] :void)
(ffi/defcfn draw-cylinder "DrawCylinder"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :float :float :float :int :uint] :void)
(ffi/defcfn draw-cylinder-ex "DrawCylinderEx"
   [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
    [:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
    :float :float :int :uint] :void)
(ffi/defcfn draw-cylinder-wires "DrawCylinderWires"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :float :float :float :int :uint] :void)
(ffi/defcfn draw-capsule "DrawCapsule"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :float :int :int :uint] :void)
(ffi/defcfn draw-plane "DrawPlane"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :uint] :void)
(ffi/defcfn draw-point-3d "DrawPoint3D"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]] :uint] :void)
(ffi/defcfn draw-line-3d "DrawLine3D"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :uint] :void)
(ffi/defcfn draw-triangle-3d "DrawTriangle3D"
  [[:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :uint] :void)
(ffi/defcfn draw-billboard "DrawBillboard"
  [[:by-value [:struct [[:position [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:target [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:up [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:fovy :float]
                        [:projection :int]]]]
   [:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   :float :uint] :void)
(ffi/defcfn draw-billboard-rec "DrawBillboardRec"
  [[:by-value [:struct [[:position [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:target [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:up [:struct [[:x :float] [:y :float] [:z :float]]]]
                        [:fovy :float]
                        [:projection :int]]]]
   [:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:width :float] [:height :float]]]]
   [:by-value [:struct [[:x :float] [:y :float] [:z :float]]]]
   [:by-value [:struct [[:x :float] [:y :float]]]]
   :uint] :void)

;; --- shaders ----------------------------------------------------------------

(def shader-layout
  (ffi/layout [:struct [[:id :uint] [:locs :pointer]]]))
(ffi/defcfn load-shader-from-memory "LoadShaderFromMemory" [:string :string]
  [:by-value [:struct [[:id :uint] [:locs :pointer]]]])
(ffi/defcfn unload-shader "UnloadShader"
  [[:by-value [:struct [[:id :uint] [:locs :pointer]]]]] :void)
(ffi/defcfn is-shader-valid "IsShaderValid"
  [[:by-value [:struct [[:id :uint] [:locs :pointer]]]]] :bool)
(ffi/defcfn get-shader-location "GetShaderLocation"
  [[:by-value [:struct [[:id :uint] [:locs :pointer]]]] :string] :int)
(ffi/defcfn set-shader-value "SetShaderValue"
  [[:by-value [:struct [[:id :uint] [:locs :pointer]]]]
   :int :pointer :int] :void)
(ffi/defcfn set-shader-value-texture "SetShaderValueTexture"
  [[:by-value [:struct [[:id :uint] [:locs :pointer]]]]
   :int
   [:by-value [:struct [[:id :uint] [:width :int] [:height :int]
                        [:mipmaps :int] [:format :int]]]]] :void)

;; --- more audio -------------------------------------------------------------

;; PlaySoundMulti/StopSoundMulti were removed in raylib 6.0: overlap sounds by
;; loading several Sound structs and calling PlaySound on each of them.

(ffi/defcfn stop-sound "StopSound"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
                       [:frame-count :uint]]]]] :void)
(ffi/defcfn pause-sound "PauseSound"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
                       [:frame-count :uint]]]]] :void)
(ffi/defcfn resume-sound "ResumeSound"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
                       [:frame-count :uint]]]]] :void)
(ffi/defcfn is-sound-playing "IsSoundPlaying"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
                       [:frame-count :uint]]]]] :bool)
(ffi/defcfn set-sound-volume "SetSoundVolume"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
                       [:frame-count :uint]]]] :float] :void)
(ffi/defcfn set-sound-pitch "SetSoundPitch"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
                       [:frame-count :uint]]]] :float] :void)
(ffi/defcfn set-sound-pan "SetSoundPan"
  [[:by-value [:struct [[:stream [:struct [[:buffer :pointer] [:processor :pointer]
                                          [:sample-rate :uint] [:sample-size :uint]
                                          [:channels :uint]]]]
                       [:frame-count :uint]]]] :float] :void)

(defn f32
  "Coerce a Clojure number to the C `float` required by a :float FFI argument.
   Jolt rejects a boxed integer there (t: invalid foreign-procedure argument)."
  [x] (float x))

(defn set-sound-volume! [sound volume] (set-sound-volume sound (f32 volume)))
(defn set-sound-pitch! [sound pitch] (set-sound-pitch sound (f32 pitch)))
(defn set-sound-pan! [sound pan] (set-sound-pan sound (f32 pan)))
