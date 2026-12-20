// The star material's uniforms, in the order QuestTube's StarField defines them (vec4s in set 3, binding 0).
// The same two as the sky's (skyBindingVert.glsl), so the stars dim, turn and fade with it. No texture.
layout (std140, set = 3, binding = 0) uniform MaterialUniform {
  vec4 skyParams;   // x = brightness, y = yaw (turns), z = not read, w = not read
  vec4 skyHorizon;  // x, y = the sky fades to black between these heights (sine of the elevation); z, w = not read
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
