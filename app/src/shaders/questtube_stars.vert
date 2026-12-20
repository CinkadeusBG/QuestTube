#version 430
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

// Stars as points of light over the sky's picture (StarPoints.kt). Each star is a small square facing the
// viewer; its corners carry where they are in the square (-1..1) and the star's colour and size.

#include <data/shaders/common.glsl>
#include <data/shaders/app2vertex.glsl>

#include <starBindingVert.glsl>

void main(){
  App2VertexUnpacked app=getApp2VertexUnpacked();

  // The sky's picture is turned by sliding it sideways (questtube_sky.vert). The stars are turned the same
  // way round the up axis so they stay where they are in the picture. The mesh's Z arrives turned over, as
  // the floor found, which is why the signs are these.
  float t=g_MaterialUniform.skyParams.y*6.28318530718;
  float c=cos(t);
  float s=sin(t);
  vec3 p=vec3(app.position.x*c+app.position.z*s,app.position.y,app.position.z*c-app.position.x*s);

  vec4 wPos4=g_PrimitiveUniform.worldFromObject*vec4(p,1.f);

  vertexOut.albedoCoord=app.uv;
  // As packed, not as the unpacked struct gives it: that squares the colour and drops the fourth number,
  // which here is the star's size.
  vertexOut.color=color;
  vertexOut.worldPosition=p; // mesh space: the direction of this point of the sky
  gl_Position=getClipFromWorld()*wPos4;

  postprocessPosition(gl_Position);
}
