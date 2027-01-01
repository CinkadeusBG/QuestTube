/**
 * Issue #56: Blend Mode. Softens the video panel's edges so the room shows through.
 * This is a panel material shader: the mesh samples `albedoSampler` at `vertexOut.albedoCoord`.
 * The fade width is `emissiveFactor.x` on the panel material (0 = the picture as it is).
 *
 * The video surface's own alpha is not used. Readable video often leaves that channel empty.
 * Interior alpha is 1; only the rim fades.
 */

#version 400
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

#include <metaSpatialSdkFragmentBase.glsl>

void main() {
    vec4 pixel = texture(albedoSampler, vertexOut.albedoCoord);
    float width = g_MaterialUniform.emissiveFactor.x;
    float fade = 1.0;
    if (width > 0.0) {
        // Distance to the nearest edge, in UV. At the edge the picture is gone; `width` in, it is solid.
        vec2 uv = vertexOut.albedoCoord;
        float edge = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
        fade = smoothstep(0.0, width, edge);
    }
    outColor = vec4(pixel.rgb, fade);
}
