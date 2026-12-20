// See skyBindingVert.glsl.
layout (std140, set = 3, binding = 0) uniform MaterialUniform {
  vec4 skyParams;
  vec4 skyHorizon;
} g_MaterialUniform;

layout(location = 0) in struct {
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

layout (location = 0) out vec4 outColor;

// The backdrop: an equirectangular picture, 2:1, the horizon along its middle.
layout (set = 3, binding = 1) uniform sampler2D sky;
