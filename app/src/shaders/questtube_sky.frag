#version 400
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

// The backdrop behind the screen (planning/07-environments.md): an equirectangular picture, dimmed by one
// number, and faded to black toward the horizon so it meets the dark floor.

#include <data/shaders/Uniforms.glsl>
#include <skyBindingFrag.glsl>

void main(){
    // The picture's colours go through as they are: an sRGB grey of 20 came out as 20 on the headset.
    // Level 0 always: the texture has no others.
    vec3 c=textureLod(sky,vertexOut.albedoCoord,0.).rgb;

    // Height above the horizon, as the sine of the angle.
    float h=normalize(vertexOut.worldPosition).y;
    float up=smoothstep(g_MaterialUniform.skyHorizon.x,g_MaterialUniform.skyHorizon.y,h);
    c*=g_MaterialUniform.skyParams.x*up;

    // A little noise, so a dim smooth sky does not band.
    float n=fract(sin(dot(gl_FragCoord.xy,vec2(12.9898,78.233)))*43758.5453);
    c+=(n-.5)*g_MaterialUniform.skyHorizon.z;

    outColor=vec4(max(c,vec3(0.)),1.);
}
