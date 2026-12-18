// The floor material's uniforms, in the order QuestTube's GlowFloor defines them (vec4s in set 3,
// binding 0). The first four keep the names heroLighting.glsl reads. Layout after Meta's Premium Media
// sample (customBindingVert.glsl, MIT).
layout (std140, set = 3, binding = 0) uniform MaterialUniform {
  vec4 emissiveFactor; // screen centre in the app's world, w = width
  vec4 albedoFactor;   // the screen's right vector in the app's world, w = height
  vec4 matParams;      // x = glow strength (0 = none), y = debug view, z = light pool scale, w = reflection scale
  vec4 stereoParams;   // xy = eye 2 offset, zw = scale; mono: 0, 0, 1, 1
  vec4 floorParams;    // rgb = floor base colour (linear), w = glow gain
  vec4 screenUp;       // the screen's up vector in the app's world
  vec4 viewer;         // the viewer's head centre in the app's world
  vec4 floorFade;      // x, y = the floor fades out between these distances from the viewer (m)
} g_MaterialUniform;

layout(location = 0) out struct {
  vec4 color;
  vec2 albedoCoord;
  vec2 roughnessMetallicCoord;
  vec2 emissiveCoord;
  vec2 occlusionCoord;
  vec2 normalCoord;
  vec3 lighting;
  vec3 worldNormal;
  vec3 worldPosition;
#if VERTEX_FORMAT_TWOUV_TANGENT == 1
  vec4 tangent;
#endif
} vertexOut;
