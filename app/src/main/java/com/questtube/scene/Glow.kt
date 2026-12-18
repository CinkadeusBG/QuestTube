package com.questtube.scene

import android.content.SharedPreferences
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.LightType
import com.meta.spatial.toolkit.ProjectionLight
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.TransformParent
import com.questtube.screen.ScreenPlacement

/**
 * Where the glow's colour comes from (decision D4, 03-architecture.md section 9). Panel registrations are
 * fixed when the app starts, so the mode is read once at startup. P6-2 switches it with the debug command
 * `glow-mode`, then restarts the app.
 */
enum class GlowMode {
    /** No light, the picture on the direct-to-surface path. */
    OFF,
    /** A second, software-decoded 144p copy in a small readable panel behind the screen. */
    G1,
    /** G1 with the copy on the hardware decoder: Horizon OS has no software AVC, VP9 or AV1 decoder (P6-2). */
    G1H,
    /** The main picture itself on the readable path. */
    G2;

    companion object {
        private const val KEY = "glow_mode"
        fun load(prefs: SharedPreferences): GlowMode =
            prefs.getString(KEY, null)?.let { n -> entries.firstOrNull { it.name == n } } ?: OFF
        fun save(prefs: SharedPreferences, mode: GlowMode) = prefs.edit().putString(KEY, mode.name).apply()
    }
}

/**
 * The light: a projection light hanging from the screen rig at its lower edge, a little toward the viewer,
 * sampling [source]'s panel. It follows when the screen is dragged.
 */
object GlowLight {
    fun create(rig: Entity, source: Entity, intensity: Float = INTENSITY, range: Float = RANGE): Entity = Entity.create(
        listOf(
            // Rig space: +Y up, -Z toward the viewer (ScreenLayout).
            Transform(Pose(Vector3(0f, -SCREEN_HALF_HEIGHT, -FORWARD))),
            TransformParent(rig),
            ProjectionLight(sourcePanel = source, lightType = LightType.POINT, intensity = intensity, range = range),
        ),
    )

    const val INTENSITY = 3f
    const val RANGE = 4f
    const val FORWARD = 0.3f
    private const val SCREEN_HALF_HEIGHT = ScreenPlacement.HEIGHT_METERS / 2
}
