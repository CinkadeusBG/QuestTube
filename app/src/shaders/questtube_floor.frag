#version 400
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

// The floor (03-architecture.md section 9): a dark base colour, plus the screen's glow and its faint
// blurred reflection from Meta's hero lighting (heroLighting.glsl, MIT).

#include <data/shaders/Uniforms.glsl>
#include <floorBindingFrag.glsl>

#include <heroLighting_frag.glsl>

void main(){
    // Debug view (matParams.y > 0.5, debug command `floor-debug on`): where the shader puts things, in rect
    // space. Red disc: the foot of the screen. Green disc: the viewer. Red lines: every metre from the
    // screen's plane. Blue tint: the side in front of the screen.
    if(g_MaterialUniform.matParams.y>.5){
        vec3 p=heroLightingVertexOut.rectSpacePos;
        vec3 c=heroLightingVertexOut.rectSpaceCamPos;
        float foot=1.-smoothstep(.25,.3,length(p.xz));
        float you=1.-smoothstep(.25,.3,length(p.xz-c.xz));
        float lines=step(.93,fract(p.z));
        float front=p.z>0.?1.:0.;
        outColor=vec4(foot+lines*.4,you,front*.25,1.);
        return;
    }

    vec3 base=g_MaterialUniform.floorParams.rgb;
    float gain=g_MaterialUniform.floorParams.w;

    vec3 glow=vec3(0.);
    if(g_MaterialUniform.matParams.x>.01&&gain>0.){
        vec4 hero=HeroLightingVertex(emissive,heroLightingVertexOut.rectSpacePos,heroLightingVertexOut.rectSpaceNormal,heroLightingVertexOut.rectSpaceCamPos,heroLightingVertexOut.screenSize);
        glow=max(hero.rgb,vec3(0.))*gain;
    }

    // The floor fades into the dark with distance from the viewer, so its edges never show.
    float away=length(vertexOut.worldPosition.xz-g_MaterialUniform.viewer.xz);
    float fade=1.-smoothstep(g_MaterialUniform.floorFade.x,g_MaterialUniform.floorFade.y,away);
    outColor=vec4((base+glow)*fade,1.);
}
