// See floorBindingVert.glsl. Textures are set 3, bindings 1+ in the order GlowFloor defines them.
layout (std140, set = 3, binding = 0) uniform MaterialUniform {
  vec4 emissiveFactor;
  vec4 albedoFactor;
  vec4 matParams;
  vec4 stereoParams;
  vec4 floorParams;
  vec4 screenUp;
  vec4 viewer;
  vec4 floorFade;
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

// The picture, sampled at high mip levels by heroLighting.glsl.
layout (set = 3, binding = 1) uniform sampler2D emissive;
