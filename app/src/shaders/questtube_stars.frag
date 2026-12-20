#version 400
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

// One star: a round point of light, added to the sky behind it. The point is worked out here, not read
// from a picture, so it is as sharp as the display and does not shimmer as the head moves.

#include <data/shaders/Uniforms.glsl>
#include <starBindingFrag.glsl>

void main(){
    vec2 p=vertexOut.albedoCoord;      // -1..1 across the star's square
    float r2=dot(p,p);
    float edge=clamp(1.-r2,0.,1.);     // nothing at the square's rim, so no square shows
    float size=vertexOut.color.a;      // 0 = an ordinary star, 1 = the largest

    // The square grows with size (StarPoints: half-width 0.126 x (1 + 5 x size) degrees) faster than the
    // point does (0.042 x (1 + 1.5 x size) degrees), so this is the point's width as a share of the square.
    float width=(1.+1.5*size)/(3.*(1.+5.*size));
    float point=exp(-r2/(2.*width*width))*edge;
    // The rest of a large star's square holds a faint glow.
    float glow=size*.35*edge*edge/(1.+60.*r2);

    // The colour came gamma-coded (a square root), to keep the faint ones' steps.
    vec3 light=vertexOut.color.rgb*vertexOut.color.rgb*(point+glow);

    // Dimmed and faded toward the horizon exactly as the sky is (questtube_sky.frag).
    float h=normalize(vertexOut.worldPosition).y;
    float up=smoothstep(g_MaterialUniform.skyHorizon.x,g_MaterialUniform.skyHorizon.y,h);

    outColor=vec4(light*(g_MaterialUniform.skyParams.x*up),1.);
}
