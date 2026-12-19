package com.questtube.scene

import android.util.Log
import android.view.Surface
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Vector3
import com.meta.spatial.runtime.StereoMode
import com.meta.spatial.toolkit.Equirect360ShapeOptions
import com.meta.spatial.toolkit.MediaPanelRenderOptions
import com.meta.spatial.toolkit.MediaPanelSettings
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.VideoSurfacePanelRegistration
import com.meta.spatial.toolkit.createPanelEntity
import com.questtube.QuestLog
import com.questtube.R
import com.questtube.youtube.streams.ProjectionShape
import com.questtube.youtube.streams.StereoLayout
import com.questtube.youtube.streams.VideoProjection

/**
 * PLY-10: VR180 on the SDK's 180 shape around the viewer, in place of the flat screen (P8-3,
 * `planning/spikes/P8-vr180.md`). The shape is its own direct-to-surface panel, built when the video
 * starts and destroyed when it ends; its shape and stereo layout are fixed when it is built. The player's
 * output moves to its surface, and back to the flat screen's after.
 *
 * It is a compositor layer at [Z_INDEX], above the eye buffer (so the void and floor do not cover it) and
 * below the UI panels, which the activity lifts to a higher layer order.
 *
 * 360 plays flat on the screen (your choice, 18 Dec 2026): YouTube's 16:9 360 formats are cubemaps,
 * which the SDK's 360 shape draws wrongly. Debug `sphere on` shows them on it anyway, for experiments.
 */
class ImmersiveVideo(
    /** Where the player draws: the sphere's surface, or the flat screen's when null. */
    private val routeSurface: (Surface?) -> Unit,
) {
    private val tag = QuestLog.tag("Immersive")
    private var entity: Entity? = null
    /** Read by the registration's settings when the sphere is built. */
    @Volatile private var buildStereo: StereoMode = StereoMode.None
    @Volatile private var buildShape: ProjectionShape = ProjectionShape.SPHERE_360

    /** Debug `sphere on`: 360 videos on the SDK's 360 shape too, though their cubemap frames show wrongly. */
    @Volatile var allow360: Boolean = false

    /** The sphere's layer order. A var only so the debug `sphere-z` command can try others (P8-2). */
    @Volatile var zIndex: Int = Z_INDEX
    /** Debug `sphere-yaw`: added to the facing direction, to find which way the SDK's shapes face. */
    @Volatile var yawOffset: Float = 0f

    /** The projection now shown on the sphere, or null while the flat screen is in use. */
    var showing: VideoProjection? = null
        private set

    val active get() = showing != null

    fun registration(): PanelRegistration = VideoSurfacePanelRegistration(
        R.id.immersive_panel,
        surfaceConsumer = { _, surface ->
            Log.i(tag, "sphere surface ready")
            if (entity != null) routeSurface(surface)
        },
        settingsCreator = {
            MediaPanelSettings(
                shape = if (buildShape == ProjectionShape.VR180) com.meta.spatial.toolkit.Equirect180ShapeOptions(radius = RADIUS_METERS)
                    else Equirect360ShapeOptions(radius = RADIUS_METERS),
                // Ignored on a direct-to-surface panel: the video sets the pixel size.
                display = com.meta.spatial.toolkit.PixelDisplayOptions(width = 3840, height = 1920),
                rendering = MediaPanelRenderOptions(stereoMode = buildStereo, zIndex = zIndex),
            )
        },
    )

    /**
     * Shows [projection] around [head], its front toward [yawDegrees]. Flat and 360 videos leave the flat
     * screen in use. True when the shape is built.
     */
    fun show(projection: VideoProjection, head: Vector3, yawDegrees: Float): Boolean {
        val drawn = projection.shape == ProjectionShape.VR180 || (projection.shape == ProjectionShape.SPHERE_360 && allow360)
        if (!drawn) { hide(); return false }
        // A resume or Try again of the same video keeps the sphere it has.
        if (entity != null && showing == projection) return true
        hide()
        buildStereo = stereoMode(projection.stereo)
        buildShape = projection.shape
        showing = projection
        entity = Entity.createPanelEntity(
            R.id.immersive_panel,
            Transform(Pose(head, Quaternion(pitch = 0f, yaw = yawDegrees + yawOffset, roll = 0f))),
        )
        Log.i(tag, "sphere for $projection at $head, yaw $yawDegrees")
        return true
    }

    /** Debug: builds the sphere again, at [head] and [yawDegrees], so a changed [zIndex] takes effect. */
    fun rebuild(head: Vector3, yawDegrees: Float) {
        val p = showing ?: return
        hide()
        show(p, head, yawDegrees)
    }

    /** Back to the flat screen. Nothing to do when it is already in use. */
    fun hide() {
        val e = entity ?: return
        entity = null
        showing = null
        routeSurface(null)
        e.destroy()
        Log.i(tag, "sphere removed; flat screen")
    }

    companion object {
        /**
         * Far enough that the menus, which hang from the screen rig 1 to 8 m away, sit inside it. A
         * sphere centred on the head shows the same picture at any radius; only moving the head shows it.
         */
        const val RADIUS_METERS = 20f
        /**
         * Above the eye buffer, below the UI panels at 2. Checked on the headset (P8-3): at -2, an underlay,
         * it shows only through holes the UI panels punch (the shape has no hole mesh of its own); at 0 its
         * order against the eye buffer changes when the menus appear.
         */
        const val Z_INDEX = 1

        /** YouTube's top-bottom puts the left eye on top, as the SDK's UpDown expects (checked in the headset). */
        fun stereoMode(layout: StereoLayout): StereoMode = when (layout) {
            StereoLayout.MONO -> StereoMode.None
            StereoLayout.TOP_BOTTOM -> StereoMode.UpDown
            StereoLayout.LEFT_RIGHT -> StereoMode.LeftRight
        }
    }
}
