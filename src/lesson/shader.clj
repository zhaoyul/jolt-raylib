(ns lesson.shader
  "A small shader laboratory: compile from strings, find uniforms, set typed
   values, and keep the Shader storage pointer alive until teardown.

   The vertex shader is raylib's standard rlgl vertex program. Fragment
   shaders are plain strings in this file, so a REPL user can edit a shader,
   reload the lesson with C-c C-k, and see the next frame change - the same
   live-development loop as the Clojure code."
  (:require [jolt.ffi :as ffi]
            [raylib.ffi :as rl]))

(def vertex-source
  "#version 330
in vec3 vertexPosition;
in vec2 vertexTexCoord;
in vec4 vertexColor;
uniform mat4 mvp;
out vec2 fragTexCoord;
out vec4 fragColor;
void main() {
    fragTexCoord = vertexTexCoord;
    fragColor = vertexColor;
    gl_Position = mvp*vec4(vertexPosition, 1.0);
}")

(def plain-fragment
  "#version 330
in vec2 fragTexCoord;
in vec4 fragColor;
uniform sampler2D texture0;
uniform vec4 colDiffuse;
out vec4 finalColor;
void main() {
    finalColor = texture(texture0, fragTexCoord)*colDiffuse*fragColor;
}")

(defn fragment
  "GLSL fragment source for one of the shader showcase scenes."
  [kind]
  (case kind
    :grayscale
    "#version 330
in vec2 fragTexCoord; in vec4 fragColor;
uniform sampler2D texture0; uniform vec4 colDiffuse;
out vec4 finalColor;
void main() {
    vec4 c = texture(texture0, fragTexCoord)*colDiffuse*fragColor;
    float g = dot(c.rgb, vec3(0.299, 0.587, 0.114));
    finalColor = vec4(vec3(g), c.a);
}"

    :palette
    "#version 330
in vec2 fragTexCoord; in vec4 fragColor;
uniform sampler2D texture0; uniform vec4 colDiffuse;
uniform float time; uniform int palette;
out vec4 finalColor;
vec3 pal(float t, vec3 a, vec3 b, vec3 c, vec3 d) {
    return a + b*cos(6.28318*(c*t + d));
}
void main() {
    vec4 texel = texture(texture0, fragTexCoord)*colDiffuse*fragColor;
    float g = dot(texel.rgb, vec3(0.299, 0.587, 0.114));
    vec3 p = (palette == 0) ? pal(g + time*0.2, vec3(0.5), vec3(0.5), vec3(1.0), vec3(0.0,0.33,0.67))
           : (palette == 1) ? pal(g + time*0.2, vec3(0.5), vec3(0.5), vec3(1.0), vec3(0.0,0.10,0.20))
           : pal(g + time*0.2, vec3(0.5), vec3(0.5), vec3(2.0,1.0,0.0), vec3(0.0,0.25,0.25));
    finalColor = vec4(p, texel.a);
}"

    :waves
    "#version 330
in vec2 fragTexCoord; in vec4 fragColor;
uniform sampler2D texture0; uniform vec4 colDiffuse;
uniform float time; uniform float amplitude;
out vec4 finalColor;
void main() {
    vec2 uv = fragTexCoord;
    uv.x += amplitude*sin(uv.y*18.0 + time*2.0);
    uv.y += amplitude*cos(uv.x*12.0 + time*1.3);
    vec4 c = texture(texture0, fract(uv))*colDiffuse*fragColor;
    finalColor = c;
}"

    :julia
    "#version 330
in vec2 fragTexCoord;
uniform vec2 resolution; uniform float time; uniform vec2 c;
out vec4 finalColor;
void main() {
    vec2 uv = (fragTexCoord*resolution - 0.5*resolution)/resolution.y;
    uv *= 3.0;
    vec2 z = uv;
    float iter = 0.0;
    for (int i = 0; i < 96; i++) {
        z = vec2(z.x*z.x - z.y*z.y, 2.0*z.x*z.y) + c;
        if (dot(z, z) > 16.0) break;
        iter += 1.0;
    }
    float t = iter/96.0;
    vec3 col = 0.5 + 0.5*cos(6.28318*(vec3(0.0,0.10,0.20) + t*3.0 + time*0.05));
    finalColor = vec4(col*(iter < 96.0 ? 1.0 : 0.05), 1.0);
}"

    :mandelbrot
    "#version 330
in vec2 fragTexCoord;
uniform vec2 resolution; uniform float zoom;
out vec4 finalColor;
void main() {
    vec2 uv = (fragTexCoord*resolution - 0.5*resolution)/resolution.y;
    vec2 c = uv*zoom + vec2(-0.7, 0.0);
    vec2 z = vec2(0.0);
    float iter = 0.0;
    for (int i = 0; i < 96; i++) {
        z = vec2(z.x*z.x - z.y*z.y, 2.0*z.x*z.y) + c;
        if (dot(z, z) > 16.0) break;
        iter += 1.0;
    }
    float t = iter/96.0;
    vec3 col = vec3(0.02, 0.02, 0.08) + vec3(t, t*t, 0.4*t);
    finalColor = vec4(col, 1.0);
}"

    :vignette
    "#version 330
in vec2 fragTexCoord; in vec4 fragColor;
uniform sampler2D texture0; uniform vec4 colDiffuse;
uniform float amount;
out vec4 finalColor;
void main() {
    vec4 c = texture(texture0, fragTexCoord)*colDiffuse*fragColor;
    vec2 d = fragTexCoord - 0.5;
    float v = clamp(1.0 - dot(d, d)*amount, 0.0, 1.0);
    finalColor = vec4(c.rgb*v, c.a);
}"

    :rounded
    "#version 330
in vec2 fragTexCoord; in vec4 fragColor;
uniform sampler2D texture0; uniform vec4 colDiffuse;
uniform float radius;
out vec4 finalColor;
void main() {
    vec2 p = abs(fragTexCoord - 0.5)*2.0;
    vec2 q = max(p - vec2(1.0 - radius), 0.0);
    float d = length(q)/radius;
    float a = 1.0 - smoothstep(0.9, 1.0, d);
    vec4 c = texture(texture0, fragTexCoord)*colDiffuse*fragColor;
    finalColor = vec4(c.rgb, c.a*a);
}"

    :scanlines
    "#version 330
in vec2 fragTexCoord; in vec4 fragColor;
uniform sampler2D texture0; uniform vec4 colDiffuse;
uniform vec2 resolution; uniform float time;
out vec4 finalColor;
void main() {
    vec4 c = texture(texture0, fragTexCoord)*colDiffuse*fragColor;
    float line = 0.85 + 0.15*sin(fragTexCoord.y*resolution.y*3.14159);
    float flicker = 0.97 + 0.03*sin(time*40.0);
    finalColor = vec4(c.rgb*line*flicker, c.a);
}"

    plain-fragment))

(defn load!
  "Compile a shader and cache its uniform locations."
  [kind]
  (let [shader (ffi/alloc rl/shader-layout)
        fs (fragment kind)]
    (rl/load-shader-from-memory shader vertex-source fs)
    {:kind kind
     :shader shader
     :locations (into {} (map (fn [name] [name (rl/get-shader-location shader name)])
                              ["time" "resolution" "c" "palette" "amplitude"
                               "amount" "radius" "zoom"]))}))

(defn valid?
  [resource]
  (boolean (and resource (rl/is-shader-valid (:shader resource)))))

(defn- set-value!
  [resource name value type]
  (let [loc (get-in resource [:locations name] -1)]
    (when (and resource (>= (int loc) 0))
      (with-open [arena (ffi/confined-arena)]
        (let [p (ffi/alloc arena (* 8 (max 1 (count value))))]
          (ffi/write-array p :float (float-array value))
          (rl/set-shader-value (:shader resource) (int loc) p (int type)))))))

(defn set-float!
  [resource name value]
  (set-value! resource name [value] rl/SHADER-UNIFORM-FLOAT))

(defn set-vec2!
  [resource name x y]
  (set-value! resource name [x y] rl/SHADER-UNIFORM-VEC2))

(defn set-int-as-float!
  "raylib's SHADER_UNIFORM_INT expects an int pointer, so it has its own path."
  [resource name value]
  (let [loc (get-in resource [:locations name] -1)]
    (when (and resource (>= (int loc) 0))
      (with-open [arena (ffi/confined-arena)]
        (let [p (ffi/alloc arena 4)
              arr (int-array [value])]
          (ffi/write-array p :int arr)
          (rl/set-shader-value (:shader resource) (int loc) p rl/SHADER-UNIFORM-INT))))))

(defn begin!
  "Run `f` inside BeginShaderMode/EndShaderMode. Invalid shaders are skipped so
   an unsupported GPU never traps the frame loop."
  [resource f]
  (if (valid? resource)
    (do
      (rl/begin-shader-mode (:shader resource))
      (try (f) (finally (rl/end-shader-mode))))
    (f)))

(defn unload!
  [resource]
  (when-let [shader (:shader resource)]
    (try (rl/unload-shader shader) (catch Throwable _ nil))
    (try (ffi/free shader) (catch Throwable _ nil)))
  nil)
