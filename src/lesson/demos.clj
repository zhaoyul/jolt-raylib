(ns lesson.demos
  "Every official raylib 6.0 example shipped under vendor/, generated from the
   example directories. Pure data: the showcases declare which upstream example
   each scene ports, and `lesson.catalog/coverage` joins the two.

   Regenerate with `python3 scripts/gen-demos.py`.")

(def upstream
  "The vendored raylib 6.0 example tree under vendor/raylib-6.0/examples/.")

(def demos
  [
   {:category :audio :name "audio_amp_envelope" :source "audio/audio_amp_envelope"}
   {:category :audio :name "audio_mixed_processor" :source "audio/audio_mixed_processor"}
   {:category :audio :name "audio_module_playing" :source "audio/audio_module_playing"}
   {:category :audio :name "audio_music_stream" :source "audio/audio_music_stream"}
   {:category :audio :name "audio_raw_stream" :source "audio/audio_raw_stream"}
   {:category :audio :name "audio_sound_loading" :source "audio/audio_sound_loading"}
   {:category :audio :name "audio_sound_multi" :source "audio/audio_sound_multi"}
   {:category :audio :name "audio_sound_positioning" :source "audio/audio_sound_positioning"}
   {:category :audio :name "audio_spectrum_visualizer" :source "audio/audio_spectrum_visualizer"}
   {:category :audio :name "audio_stream_callback" :source "audio/audio_stream_callback"}
   {:category :audio :name "audio_stream_effects" :source "audio/audio_stream_effects"}
   {:category :core :name "core_2d_camera" :source "core/core_2d_camera"}
   {:category :core :name "core_2d_camera_mouse_zoom" :source "core/core_2d_camera_mouse_zoom"}
   {:category :core :name "core_2d_camera_platformer" :source "core/core_2d_camera_platformer"}
   {:category :core :name "core_2d_camera_split_screen" :source "core/core_2d_camera_split_screen"}
   {:category :core :name "core_3d_camera_first_person" :source "core/core_3d_camera_first_person"}
   {:category :core :name "core_3d_camera_fps" :source "core/core_3d_camera_fps"}
   {:category :core :name "core_3d_camera_free" :source "core/core_3d_camera_free"}
   {:category :core :name "core_3d_camera_mode" :source "core/core_3d_camera_mode"}
   {:category :core :name "core_3d_camera_split_screen" :source "core/core_3d_camera_split_screen"}
   {:category :core :name "core_3d_picking" :source "core/core_3d_picking"}
   {:category :core :name "core_automation_events" :source "core/core_automation_events"}
   {:category :core :name "core_basic_screen_manager" :source "core/core_basic_screen_manager"}
   {:category :core :name "core_basic_window" :source "core/core_basic_window"}
   {:category :core :name "core_clipboard_text" :source "core/core_clipboard_text"}
   {:category :core :name "core_compute_hash" :source "core/core_compute_hash"}
   {:category :core :name "core_custom_frame_control" :source "core/core_custom_frame_control"}
   {:category :core :name "core_custom_logging" :source "core/core_custom_logging"}
   {:category :core :name "core_delta_time" :source "core/core_delta_time"}
   {:category :core :name "core_directory_files" :source "core/core_directory_files"}
   {:category :core :name "core_drop_files" :source "core/core_drop_files"}
   {:category :core :name "core_highdpi_demo" :source "core/core_highdpi_demo"}
   {:category :core :name "core_highdpi_testbed" :source "core/core_highdpi_testbed"}
   {:category :core :name "core_input_actions" :source "core/core_input_actions"}
   {:category :core :name "core_input_gamepad" :source "core/core_input_gamepad"}
   {:category :core :name "core_input_gestures" :source "core/core_input_gestures"}
   {:category :core :name "core_input_gestures_testbed" :source "core/core_input_gestures_testbed"}
   {:category :core :name "core_input_keys" :source "core/core_input_keys"}
   {:category :core :name "core_input_mouse" :source "core/core_input_mouse"}
   {:category :core :name "core_input_mouse_wheel" :source "core/core_input_mouse_wheel"}
   {:category :core :name "core_input_multitouch" :source "core/core_input_multitouch"}
   {:category :core :name "core_input_virtual_controls" :source "core/core_input_virtual_controls"}
   {:category :core :name "core_keyboard_testbed" :source "core/core_keyboard_testbed"}
   {:category :core :name "core_monitor_detector" :source "core/core_monitor_detector"}
   {:category :core :name "core_random_sequence" :source "core/core_random_sequence"}
   {:category :core :name "core_random_values" :source "core/core_random_values"}
   {:category :core :name "core_render_texture" :source "core/core_render_texture"}
   {:category :core :name "core_scissor_test" :source "core/core_scissor_test"}
   {:category :core :name "core_screen_recording" :source "core/core_screen_recording"}
   {:category :core :name "core_smooth_pixelperfect" :source "core/core_smooth_pixelperfect"}
   {:category :core :name "core_storage_values" :source "core/core_storage_values"}
   {:category :core :name "core_text_file_loading" :source "core/core_text_file_loading"}
   {:category :core :name "core_undo_redo" :source "core/core_undo_redo"}
   {:category :core :name "core_viewport_scaling" :source "core/core_viewport_scaling"}
   {:category :core :name "core_vr_simulator" :source "core/core_vr_simulator"}
   {:category :core :name "core_window_flags" :source "core/core_window_flags"}
   {:category :core :name "core_window_letterbox" :source "core/core_window_letterbox"}
   {:category :core :name "core_window_should_close" :source "core/core_window_should_close"}
   {:category :core :name "core_window_web" :source "core/core_window_web"}
   {:category :core :name "core_world_screen" :source "core/core_world_screen"}
   {:category :models :name "models_animation_blend_custom" :source "models/models_animation_blend_custom"}
   {:category :models :name "models_animation_blending" :source "models/models_animation_blending"}
   {:category :models :name "models_animation_gpu_skinning" :source "models/models_animation_gpu_skinning"}
   {:category :models :name "models_animation_timing" :source "models/models_animation_timing"}
   {:category :models :name "models_basic_voxel" :source "models/models_basic_voxel"}
   {:category :models :name "models_billboard_rendering" :source "models/models_billboard_rendering"}
   {:category :models :name "models_bone_socket" :source "models/models_bone_socket"}
   {:category :models :name "models_box_collisions" :source "models/models_box_collisions"}
   {:category :models :name "models_cubicmap_rendering" :source "models/models_cubicmap_rendering"}
   {:category :models :name "models_decals" :source "models/models_decals"}
   {:category :models :name "models_directional_billboard" :source "models/models_directional_billboard"}
   {:category :models :name "models_first_person_maze" :source "models/models_first_person_maze"}
   {:category :models :name "models_geometric_shapes" :source "models/models_geometric_shapes"}
   {:category :models :name "models_heightmap_rendering" :source "models/models_heightmap_rendering"}
   {:category :models :name "models_loading" :source "models/models_loading"}
   {:category :models :name "models_loading_gltf" :source "models/models_loading_gltf"}
   {:category :models :name "models_loading_iqm" :source "models/models_loading_iqm"}
   {:category :models :name "models_loading_m3d" :source "models/models_loading_m3d"}
   {:category :models :name "models_loading_vox" :source "models/models_loading_vox"}
   {:category :models :name "models_mesh_generation" :source "models/models_mesh_generation"}
   {:category :models :name "models_mesh_picking" :source "models/models_mesh_picking"}
   {:category :models :name "models_orthographic_projection" :source "models/models_orthographic_projection"}
   {:category :models :name "models_point_rendering" :source "models/models_point_rendering"}
   {:category :models :name "models_rlgl_solar_system" :source "models/models_rlgl_solar_system"}
   {:category :models :name "models_rotating_cube" :source "models/models_rotating_cube"}
   {:category :models :name "models_skybox_rendering" :source "models/models_skybox_rendering"}
   {:category :models :name "models_tesseract_view" :source "models/models_tesseract_view"}
   {:category :models :name "models_textured_cube" :source "models/models_textured_cube"}
   {:category :models :name "models_waving_cubes" :source "models/models_waving_cubes"}
   {:category :models :name "models_yaw_pitch_roll" :source "models/models_yaw_pitch_roll"}
   {:category :others :name "embedded_files_loading" :source "others/embedded_files_loading"}
   {:category :others :name "raylib_opengl_interop" :source "others/raylib_opengl_interop"}
   {:category :others :name "rlgl_standalone" :source "others/rlgl_standalone"}
   {:category :shaders :name "shaders_ascii_rendering" :source "shaders/shaders_ascii_rendering"}
   {:category :shaders :name "shaders_basic_lighting" :source "shaders/shaders_basic_lighting"}
   {:category :shaders :name "shaders_basic_pbr" :source "shaders/shaders_basic_pbr"}
   {:category :shaders :name "shaders_cel_shading" :source "shaders/shaders_cel_shading"}
   {:category :shaders :name "shaders_color_correction" :source "shaders/shaders_color_correction"}
   {:category :shaders :name "shaders_custom_uniform" :source "shaders/shaders_custom_uniform"}
   {:category :shaders :name "shaders_deferred_rendering" :source "shaders/shaders_deferred_rendering"}
   {:category :shaders :name "shaders_depth_rendering" :source "shaders/shaders_depth_rendering"}
   {:category :shaders :name "shaders_depth_writing" :source "shaders/shaders_depth_writing"}
   {:category :shaders :name "shaders_eratosthenes_sieve" :source "shaders/shaders_eratosthenes_sieve"}
   {:category :shaders :name "shaders_fog_rendering" :source "shaders/shaders_fog_rendering"}
   {:category :shaders :name "shaders_game_of_life" :source "shaders/shaders_game_of_life"}
   {:category :shaders :name "shaders_hot_reloading" :source "shaders/shaders_hot_reloading"}
   {:category :shaders :name "shaders_hybrid_rendering" :source "shaders/shaders_hybrid_rendering"}
   {:category :shaders :name "shaders_julia_set" :source "shaders/shaders_julia_set"}
   {:category :shaders :name "shaders_lightmap_rendering" :source "shaders/shaders_lightmap_rendering"}
   {:category :shaders :name "shaders_mandelbrot_set" :source "shaders/shaders_mandelbrot_set"}
   {:category :shaders :name "shaders_mesh_instancing" :source "shaders/shaders_mesh_instancing"}
   {:category :shaders :name "shaders_model_shader" :source "shaders/shaders_model_shader"}
   {:category :shaders :name "shaders_multi_sample2d" :source "shaders/shaders_multi_sample2d"}
   {:category :shaders :name "shaders_normalmap_rendering" :source "shaders/shaders_normalmap_rendering"}
   {:category :shaders :name "shaders_palette_switch" :source "shaders/shaders_palette_switch"}
   {:category :shaders :name "shaders_postprocessing" :source "shaders/shaders_postprocessing"}
   {:category :shaders :name "shaders_raymarching_rendering" :source "shaders/shaders_raymarching_rendering"}
   {:category :shaders :name "shaders_rlgl_compute" :source "shaders/shaders_rlgl_compute"}
   {:category :shaders :name "shaders_rounded_rectangle" :source "shaders/shaders_rounded_rectangle"}
   {:category :shaders :name "shaders_shadowmap_rendering" :source "shaders/shaders_shadowmap_rendering"}
   {:category :shaders :name "shaders_shapes_textures" :source "shaders/shaders_shapes_textures"}
   {:category :shaders :name "shaders_simple_mask" :source "shaders/shaders_simple_mask"}
   {:category :shaders :name "shaders_spotlight_rendering" :source "shaders/shaders_spotlight_rendering"}
   {:category :shaders :name "shaders_texture_outline" :source "shaders/shaders_texture_outline"}
   {:category :shaders :name "shaders_texture_rendering" :source "shaders/shaders_texture_rendering"}
   {:category :shaders :name "shaders_texture_tiling" :source "shaders/shaders_texture_tiling"}
   {:category :shaders :name "shaders_texture_waves" :source "shaders/shaders_texture_waves"}
   {:category :shaders :name "shaders_vertex_displacement" :source "shaders/shaders_vertex_displacement"}
   {:category :shapes :name "shapes_ball_physics" :source "shapes/shapes_ball_physics"}
   {:category :shapes :name "shapes_basic_shapes" :source "shapes/shapes_basic_shapes"}
   {:category :shapes :name "shapes_bouncing_ball" :source "shapes/shapes_bouncing_ball"}
   {:category :shapes :name "shapes_bullet_hell" :source "shapes/shapes_bullet_hell"}
   {:category :shapes :name "shapes_circle_sector_drawing" :source "shapes/shapes_circle_sector_drawing"}
   {:category :shapes :name "shapes_clock_of_clocks" :source "shapes/shapes_clock_of_clocks"}
   {:category :shapes :name "shapes_collision_area" :source "shapes/shapes_collision_area"}
   {:category :shapes :name "shapes_colors_palette" :source "shapes/shapes_colors_palette"}
   {:category :shapes :name "shapes_dashed_line" :source "shapes/shapes_dashed_line"}
   {:category :shapes :name "shapes_digital_clock" :source "shapes/shapes_digital_clock"}
   {:category :shapes :name "shapes_double_pendulum" :source "shapes/shapes_double_pendulum"}
   {:category :shapes :name "shapes_easings_ball" :source "shapes/shapes_easings_ball"}
   {:category :shapes :name "shapes_easings_box" :source "shapes/shapes_easings_box"}
   {:category :shapes :name "shapes_easings_rectangles" :source "shapes/shapes_easings_rectangles"}
   {:category :shapes :name "shapes_easings_testbed" :source "shapes/shapes_easings_testbed"}
   {:category :shapes :name "shapes_ellipse_collision" :source "shapes/shapes_ellipse_collision"}
   {:category :shapes :name "shapes_following_eyes" :source "shapes/shapes_following_eyes"}
   {:category :shapes :name "shapes_hilbert_curve" :source "shapes/shapes_hilbert_curve"}
   {:category :shapes :name "shapes_kaleidoscope" :source "shapes/shapes_kaleidoscope"}
   {:category :shapes :name "shapes_lines_bezier" :source "shapes/shapes_lines_bezier"}
   {:category :shapes :name "shapes_lines_drawing" :source "shapes/shapes_lines_drawing"}
   {:category :shapes :name "shapes_logo_raylib" :source "shapes/shapes_logo_raylib"}
   {:category :shapes :name "shapes_logo_raylib_anim" :source "shapes/shapes_logo_raylib_anim"}
   {:category :shapes :name "shapes_math_angle_rotation" :source "shapes/shapes_math_angle_rotation"}
   {:category :shapes :name "shapes_math_sine_cosine" :source "shapes/shapes_math_sine_cosine"}
   {:category :shapes :name "shapes_mouse_trail" :source "shapes/shapes_mouse_trail"}
   {:category :shapes :name "shapes_penrose_tile" :source "shapes/shapes_penrose_tile"}
   {:category :shapes :name "shapes_pie_chart" :source "shapes/shapes_pie_chart"}
   {:category :shapes :name "shapes_rectangle_advanced" :source "shapes/shapes_rectangle_advanced"}
   {:category :shapes :name "shapes_rectangle_scaling" :source "shapes/shapes_rectangle_scaling"}
   {:category :shapes :name "shapes_recursive_tree" :source "shapes/shapes_recursive_tree"}
   {:category :shapes :name "shapes_ring_drawing" :source "shapes/shapes_ring_drawing"}
   {:category :shapes :name "shapes_rlgl_color_wheel" :source "shapes/shapes_rlgl_color_wheel"}
   {:category :shapes :name "shapes_rlgl_triangle" :source "shapes/shapes_rlgl_triangle"}
   {:category :shapes :name "shapes_rounded_rectangle_drawing" :source "shapes/shapes_rounded_rectangle_drawing"}
   {:category :shapes :name "shapes_simple_particles" :source "shapes/shapes_simple_particles"}
   {:category :shapes :name "shapes_splines_drawing" :source "shapes/shapes_splines_drawing"}
   {:category :shapes :name "shapes_starfield_effect" :source "shapes/shapes_starfield_effect"}
   {:category :shapes :name "shapes_top_down_lights" :source "shapes/shapes_top_down_lights"}
   {:category :shapes :name "shapes_triangle_strip" :source "shapes/shapes_triangle_strip"}
   {:category :shapes :name "shapes_vector_angle" :source "shapes/shapes_vector_angle"}
   {:category :text :name "text_3d_drawing" :source "text/text_3d_drawing"}
   {:category :text :name "text_codepoints_loading" :source "text/text_codepoints_loading"}
   {:category :text :name "text_font_filters" :source "text/text_font_filters"}
   {:category :text :name "text_font_loading" :source "text/text_font_loading"}
   {:category :text :name "text_font_sdf" :source "text/text_font_sdf"}
   {:category :text :name "text_font_spritefont" :source "text/text_font_spritefont"}
   {:category :text :name "text_format_text" :source "text/text_format_text"}
   {:category :text :name "text_inline_styling" :source "text/text_inline_styling"}
   {:category :text :name "text_input_box" :source "text/text_input_box"}
   {:category :text :name "text_rectangle_bounds" :source "text/text_rectangle_bounds"}
   {:category :text :name "text_sprite_fonts" :source "text/text_sprite_fonts"}
   {:category :text :name "text_strings_management" :source "text/text_strings_management"}
   {:category :text :name "text_unicode_emojis" :source "text/text_unicode_emojis"}
   {:category :text :name "text_unicode_ranges" :source "text/text_unicode_ranges"}
   {:category :text :name "text_words_alignment" :source "text/text_words_alignment"}
   {:category :text :name "text_writing_anim" :source "text/text_writing_anim"}
   {:category :textures :name "textures_background_scrolling" :source "textures/textures_background_scrolling"}
   {:category :textures :name "textures_blend_modes" :source "textures/textures_blend_modes"}
   {:category :textures :name "textures_bunnymark" :source "textures/textures_bunnymark"}
   {:category :textures :name "textures_cellular_automata" :source "textures/textures_cellular_automata"}
   {:category :textures :name "textures_clipboard_image" :source "textures/textures_clipboard_image"}
   {:category :textures :name "textures_fog_of_war" :source "textures/textures_fog_of_war"}
   {:category :textures :name "textures_framebuffer_rendering" :source "textures/textures_framebuffer_rendering"}
   {:category :textures :name "textures_gif_player" :source "textures/textures_gif_player"}
   {:category :textures :name "textures_image_channel" :source "textures/textures_image_channel"}
   {:category :textures :name "textures_image_drawing" :source "textures/textures_image_drawing"}
   {:category :textures :name "textures_image_generation" :source "textures/textures_image_generation"}
   {:category :textures :name "textures_image_kernel" :source "textures/textures_image_kernel"}
   {:category :textures :name "textures_image_loading" :source "textures/textures_image_loading"}
   {:category :textures :name "textures_image_processing" :source "textures/textures_image_processing"}
   {:category :textures :name "textures_image_rotate" :source "textures/textures_image_rotate"}
   {:category :textures :name "textures_image_text" :source "textures/textures_image_text"}
   {:category :textures :name "textures_logo_raylib" :source "textures/textures_logo_raylib"}
   {:category :textures :name "textures_magnifying_glass" :source "textures/textures_magnifying_glass"}
   {:category :textures :name "textures_mouse_painting" :source "textures/textures_mouse_painting"}
   {:category :textures :name "textures_npatch_drawing" :source "textures/textures_npatch_drawing"}
   {:category :textures :name "textures_particles_blending" :source "textures/textures_particles_blending"}
   {:category :textures :name "textures_polygon_drawing" :source "textures/textures_polygon_drawing"}
   {:category :textures :name "textures_raw_data" :source "textures/textures_raw_data"}
   {:category :textures :name "textures_screen_buffer" :source "textures/textures_screen_buffer"}
   {:category :textures :name "textures_sprite_animation" :source "textures/textures_sprite_animation"}
   {:category :textures :name "textures_sprite_button" :source "textures/textures_sprite_button"}
   {:category :textures :name "textures_sprite_explosion" :source "textures/textures_sprite_explosion"}
   {:category :textures :name "textures_sprite_stacking" :source "textures/textures_sprite_stacking"}
   {:category :textures :name "textures_srcrec_dstrec" :source "textures/textures_srcrec_dstrec"}
   {:category :textures :name "textures_textured_curve" :source "textures/textures_textured_curve"}
   {:category :textures :name "textures_tiled_drawing" :source "textures/textures_tiled_drawing"}
   {:category :textures :name "textures_to_image" :source "textures/textures_to_image"}
  ])

(defn by-category
  "Pure: group the upstream demos by their raylib example directory."
  []
  (reduce (fn [m {:keys [category] :as d}]
            (update m category (fnil conj []) d))
          {} demos))

(defn names
  "Every upstream example name, handy for grepping a port."
  []
  (mapv :name demos))

(defn find-source
  "Pure: the upstream demo records whose source contains `fragment`."
  [fragment]
  (filterv #(re-find (re-pattern (str fragment)) (:source %)) demos))
