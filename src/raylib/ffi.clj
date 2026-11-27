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

;; ---------------------------------------------------------------------------
;; Drawing (rshapes, rtext)
;; ---------------------------------------------------------------------------

(ffi/defcfn clear-background "ClearBackground" [:uint] :void)
(ffi/defcfn draw-rectangle "DrawRectangle" [:int :int :int :int :uint] :void)
(ffi/defcfn draw-circle "DrawCircle" [:int :int :float :uint] :void)
(ffi/defcfn draw-text "DrawText" [:string :int :int :int :uint] :void)
;; Width in pixels of `text` at `font-size`; used for centering labels.
(ffi/defcfn measure-text "MeasureText" [:string :int] :int)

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
(def BLANK    (rgba 0 0 0 0))
