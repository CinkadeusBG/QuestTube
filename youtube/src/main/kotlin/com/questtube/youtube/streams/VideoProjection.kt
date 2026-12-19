package com.questtube.youtube.streams

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** How a video is meant to be seen (PLY-10, P8-1). */
enum class ProjectionShape { FLAT, SPHERE_360, VR180 }

/** How the two eyes' pictures share one frame. */
enum class StereoLayout { MONO, TOP_BOTTOM, LEFT_RIGHT }

/**
 * A video's projection, read from a `player` response. [raw] is YouTube's own name, kept for the log
 * and for names not seen yet.
 *
 * Seen 18 Dec 2026, signed-in TV `player` (STATUS, P8-1):
 * - 360 mono: the adaptive video formats say `EQUIRECTANGULAR`.
 * - 360 stereo: `EQUIRECTANGULAR_THREED_TOP_BOTTOM`.
 * - VR180: the formats say `RECTANGULAR`, and `playerConfig.vrConfig.partialSpherical` is true. Android VR
 *   names the same formats `MESH`.
 * - The muxed format (itag 18) and audio always say `RECTANGULAR`, so only adaptive video formats count.
 */
data class VideoProjection(val shape: ProjectionShape, val stereo: StereoLayout, val raw: String?) {
    val isImmersive get() = shape != ProjectionShape.FLAT

    override fun toString() = if (shape == ProjectionShape.FLAT && raw == null) "flat" else "$shape $stereo (${raw ?: "-"})"

    companion object {
        val FLAT = VideoProjection(ProjectionShape.FLAT, StereoLayout.MONO, null)

        /** From a whole `player` response. A response without formats is flat. */
        fun fromPlayer(player: JsonObject): VideoProjection {
            val adaptive = ((player["streamingData"] as? JsonObject)?.get("adaptiveFormats") as? JsonArray).orEmpty()
                .mapNotNull { it as? JsonObject }
                .filter { (it["mimeType"] as? JsonPrimitive)?.contentOrNull?.startsWith("video/") == true }
                .mapNotNull { (it["projectionType"] as? JsonPrimitive)?.contentOrNull }
            val partial = (((player["playerConfig"] as? JsonObject)?.get("vrConfig") as? JsonObject)
                ?.get("partialSpherical") as? JsonPrimitive)?.booleanOrNull == true
            return fromNames(adaptive, partial)
        }

        /** From already-parsed formats (the Android VR resolver keeps `projectionType` on each). */
        fun fromFormats(formats: List<StreamFormat>): VideoProjection =
            fromNames(formats.filter { it.isVideo && it.itag != 18 }.mapNotNull { it.projection }, partialSpherical = false)

        /**
         * The first video format name that is not `RECTANGULAR` decides. VR180 (P8-3 checks the layout):
         * the VR180 format stores the two eyes side by side (Google spatial-media `docs/vr180.md`).
         */
        fun fromNames(names: List<String>, partialSpherical: Boolean): VideoProjection {
            val name = names.firstOrNull { it != "RECTANGULAR" }
            if (partialSpherical || name == "MESH") return VideoProjection(ProjectionShape.VR180, StereoLayout.LEFT_RIGHT, name ?: "partialSpherical")
            if (name == null) return FLAT
            if (name.startsWith("EQUIRECTANGULAR")) {
                val stereo = when {
                    "TOP_BOTTOM" in name -> StereoLayout.TOP_BOTTOM
                    "LEFT_RIGHT" in name -> StereoLayout.LEFT_RIGHT
                    else -> StereoLayout.MONO
                }
                return VideoProjection(ProjectionShape.SPHERE_360, stereo, name)
            }
            // Cubemap layouts and anything new: shown flat until a phase handles them (P8-4).
            return VideoProjection(ProjectionShape.FLAT, StereoLayout.MONO, name)
        }

        /** A list tile's badge: "VR180" or "360°", as YouTube labels them. */
        fun fromBadges(labels: List<String>): ProjectionShape = when {
            labels.any { it.equals("VR180", ignoreCase = true) } -> ProjectionShape.VR180
            labels.any { it.trim() == "360°" } -> ProjectionShape.SPHERE_360
            else -> ProjectionShape.FLAT
        }
    }
}
