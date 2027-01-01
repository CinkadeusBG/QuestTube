/**
 * Issue #56: Blend Mode. Softens the video panel's edges so the room shows through.
 * Same post-process layout as Meta's Spatial Scanner sample (`customPanel.frag`): the panel
 * texture on binding 0/1, UVs in `otc`. The fade width is `userParam0.x` (0 = the picture as it is).
 */

#version 400
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

#include <data/shaders/Uniforms.glsl>

layout (location = 0) out vec4 outColor;
layout (location = 0) in vec2 otc;

layout (binding = 0) uniform texture2D tex;
layout (binding = 1) uniform sampler samp;

void main() {
    vec4 pixel = texture(sampler2D(tex, samp), otc);
    float width = g_ViewUniform.userParam0.x;
    if (width <= 0.0) {
        outColor = pixel;
        return;
    }
    // Distance to the nearest edge, in UV. At the edge the picture is gone; `width` in, it is solid.
    float edge = min(min(otc.x, 1.0 - otc.x), min(otc.y, 1.0 - otc.y));
    float fade = smoothstep(0.0, width, edge);
    outColor = vec4(pixel.rgb, pixel.a * fade);
}
