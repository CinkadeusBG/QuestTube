#version 430
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

// The backdrop behind the screen (planning/07-environments.md). A big dome around the origin. Each vertex
// carries where it is in the picture (SkyDome builds the mesh that way), so the fragment stage is one
// texture read: looking the picture up by direction there cost about 5 GPU points at 90 Hz (19 Dec 2026).

#include <data/shaders/common.glsl>
#include <data/shaders/app2vertex.glsl>

#include <skyBindingVert.glsl>

void main(){
  App2VertexUnpacked app=getApp2VertexUnpacked();

  vec4 wPos4=g_PrimitiveUniform.worldFromObject*vec4(app.position,1.f);

  // Yaw turns the picture about the up axis: a shift along it, in turns. The sampler repeats sideways.
  vertexOut.albedoCoord=vec2(app.uv.x+g_MaterialUniform.skyParams.y,app.uv.y);
  vertexOut.worldPosition=app.position; // mesh space: the direction of this point of the sky
  gl_Position=getClipFromWorld()*wPos4;

  postprocessPosition(gl_Position);
}
