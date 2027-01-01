#version 430
#extension GL_ARB_separate_shader_objects:enable
#extension GL_ARB_shading_language_420pack:enable

// Issue #56: Blend Mode draws the video as a mesh, so this is a panel material shader.
#include <metaSpatialSdkDefaultVertex.glsl>
