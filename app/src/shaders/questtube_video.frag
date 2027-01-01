#version 400
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

// Blend Mode (issue #56): the picture's edges fade out and soften, so the room shows through them.
// albedoFactor.z = picture width/height, albedoFactor.w = fade width in UV of the short side (VideoBlend).

#include <data/shaders/Uniforms.glsl>
#include <metaSpatialSdkFragmentBase.glsl>

void main(){
    vec2 uv=vertexOut.albedoCoord;
    float aspect=max(g_MaterialUniform.albedoFactor.z,0.001);
    float fade=g_MaterialUniform.albedoFactor.w;
    vec4 sharp=texture(albedoSampler,uv);
    // Soften the rim: a higher mip near the edge, the sharp picture in the middle.
    float dx=min(uv.x,1.-uv.x)*aspect;
    float dy=min(uv.y,1.-uv.y);
    float edge=min(dx,dy);
    float t=fade>0.?clamp(edge/fade,0.,1.):1.;
    float alpha=t*t*(3.-2.*t);
    float lod=fade>0.?(1.-alpha)*3.:0.;
    vec4 soft=textureLod(albedoSampler,uv,lod);
    vec4 pixel=mix(soft,sharp,alpha);
    outColor=vec4(pixel.rgb,pixel.a*alpha);
}
