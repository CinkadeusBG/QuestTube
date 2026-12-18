#version 430
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

// The floor (03-architecture.md section 9). Vertex stage after Meta's mruk_hero_lighting.vert (MIT).

#include <data/shaders/common.glsl>
#include <data/shaders/app2vertex.glsl>

#include <floorBindingVert.glsl>
#include <heroLighting_vert.glsl>

// Rect space, as hero lighting expects it: origin at the screen's centre, x along the screen's right,
// y along its up, +z out of its face toward the viewer. Built in the floor mesh's own space (the floor sits
// at the origin, unrotated); GlowFloor sends the screen and the viewer already in that space.
vec3 ToRect(vec3 p,vec3 centre,vec3 right,vec3 up,vec3 front){
  vec3 d=p-centre;
  return vec3(dot(d,right),dot(d,up),dot(d,front));
}

void main(){
  App2VertexUnpacked app=getApp2VertexUnpacked();

  vec4 wPos4=g_PrimitiveUniform.worldFromObject*vec4(app.position,1.f);

  vec3 centre=g_MaterialUniform.emissiveFactor.xyz;
  vec3 right=normalize(g_MaterialUniform.albedoFactor.xyz);
  vec3 up=normalize(g_MaterialUniform.screenUp.xyz);
  // The screen faces the viewer along its local -Z in the app's world. GlowFloor flips Z into this space,
  // which turns the handedness, so that direction is now right x up.
  vec3 front=cross(right,up);
  // The eye: the head centre from the app, plus this eye's small offset from the centre.
  vec3 mid=.5*(g_ViewUniform.eyeCenter0.xyz+g_ViewUniform.eyeCenter1.xyz);
  vec3 eye=g_MaterialUniform.viewer.xyz+(GetEyePosition()-mid);

  heroLightingVertexOut.rectSpacePos=ToRect(app.position,centre,right,up,front);
  heroLightingVertexOut.rectSpaceCamPos=ToRect(eye,centre,right,up,front);
  heroLightingVertexOut.rectSpaceNormal=vec3(dot(app.normal,right),dot(app.normal,up),dot(app.normal,front));
  heroLightingVertexOut.screenSize=vec3(g_MaterialUniform.emissiveFactor.w,g_MaterialUniform.albedoFactor.w,0.);

  vertexOut.worldPosition=app.position; // mesh space, for the edge fade
  gl_Position=getClipFromWorld()*wPos4;

  postprocessPosition(gl_Position);
}
