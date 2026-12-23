package com.questtube.screen

import com.questtube.state.AppState
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The six panel entities (`03-architecture.md` 6.3). */
enum class PanelId { SCREEN_UI, SCREEN_VIDEO, LEFT, RIGHT, TOP, TRANSPORT }

data class PanelSize(val width: Float, val height: Float)

/**
 * A pose relative to the screen rig, whose origin is the screen's centre. +X is to the viewer's right,
 * +Y up, -Z toward the viewer. [yawDegrees] turns the panel about Y; positive turns its right edge
 * toward the viewer.
 */
data class LocalPose(val x: Float, val y: Float, val z: Float, val yawDegrees: Float)

/**
 * Where each panel sits around the screen. Pure, so the geometry is tested on the PC. Side panels keep
 * their own size, hinge on the screen's edges and are angled [SIDE_ANGLE_DEGREES] inward, outer edge
 * toward the viewer. The top bar sits above the screen; the transport bar floats just in front of the
 * screen's lower edge.
 */
object ScreenLayout {
    val SCREEN = PanelSize(ScreenPlacement.WIDTH_METERS, ScreenPlacement.HEIGHT_METERS)
    /** 0.9 m wide until issue #12, which asked for about a quarter more. */
    val SIDE = PanelSize(1.125f, 1.8f)
    val TOP = PanelSize(2.6f, 0.22f)
    /**
     * The bar is the bottom 0.464 m (232 dp): the video's title, the seek bar, and the times and buttons. The
     * panel reaches 1.64 m up so the player settings menu (P5-5) opens above the bar inside it; the panel is
     * transparent, so the extra height is invisible. It was 1.24 m until issue #12: a menu with four rows of
     * qualities is 1.13 m tall, and at 1.24 m it squeezed the bar's times and buttons out of the panel. Then
     * 1.52 m until the title's line was added to the bar (21 Dec 2026), which took 0.104 m of the menu's room.
     */
    val TRANSPORT = PanelSize(2.8f, 1.64f)

    const val SIDE_ANGLE_DEGREES = 25f
    const val GAP = 0.05f
    /** How far in front of the screen the transport bar floats. */
    const val TRANSPORT_LIFT = 0.04f

    fun size(id: PanelId): PanelSize = when (id) {
        PanelId.SCREEN_UI, PanelId.SCREEN_VIDEO -> SCREEN
        PanelId.LEFT, PanelId.RIGHT -> SIDE
        PanelId.TOP -> TOP
        PanelId.TRANSPORT -> TRANSPORT
    }

    /** Curved screen radius (`03-architecture.md` 6.5): starts at the default viewing distance. */
    const val CURVE_RADIUS = 3.5f

    /** Half the curved screen's angle, in radians: its arc is the flat screen's width. */
    val curveHalfAngle: Double get() = SCREEN.width / 2.0 / CURVE_RADIUS

    /**
     * Where a cylinder panel's entity sits along Z. The entity is the cylinder's axis and the arc is one radius
     * in front of it (measured on the headset in P3-8), so the entity goes one radius toward the viewer.
     */
    const val CURVE_ENTITY_Z = -CURVE_RADIUS

    /**
     * How far behind the screen's page the video sits. The two fill the same place, and with Settings or the
     * sleep timer's dialog over a video both are on show (issues #29, #30). At exactly the same depth the
     * pointer has no reason to land on the page and not on the video behind it, which takes no input: the
     * stick then found no list under the pointer, and presses went astray (the owner's report, 20 Dec 2026).
     * A centimetre is far too little to see and plenty for the pointer, which takes the nearer panel.
     */
    const val VIDEO_BEHIND = 0.01f

    fun pose(id: PanelId, curved: Boolean = false): LocalPose = when (id) {
        PanelId.SCREEN_UI -> LocalPose(0f, 0f, if (curved) CURVE_ENTITY_Z else 0f, 0f)
        PanelId.SCREEN_VIDEO -> LocalPose(0f, 0f, (if (curved) CURVE_ENTITY_Z else 0f) + VIDEO_BEHIND, 0f)
        PanelId.LEFT -> side(-1f, curved)
        PanelId.RIGHT -> side(1f, curved)
        PanelId.TOP -> LocalPose(0f, SCREEN.height / 2 + GAP + TOP.height / 2, 0f, 0f)
        PanelId.TRANSPORT -> LocalPose(0f, -SCREEN.height / 2 + TRANSPORT.height / 2 + 0.06f, -TRANSPORT_LIFT - (if (curved) sagitta(TRANSPORT.width / 2) else 0f), 0f)
    }

    /** How far the curved screen has come toward the viewer at [x] metres from its centre. */
    fun sagitta(x: Float): Float = CURVE_RADIUS - sqrt(CURVE_RADIUS * CURVE_RADIUS - x * x)

    /**
     * [side] is -1 for left, +1 for right. Flat: the hinge is the screen's edge. Curved: the screen's edge
     * has come toward the viewer around the arc, so the hinge moves with it and the panel turns by the
     * arc's angle as well, keeping the same 25° to the screen's edge.
     */
    private fun side(side: Float, curved: Boolean): LocalPose {
        val edgeAngle = if (curved) curveHalfAngle else 0.0
        val hingeX = if (curved) (CURVE_RADIUS * sin(edgeAngle)).toFloat() else SCREEN.width / 2
        val hingeZ = if (curved) -(CURVE_RADIUS * (1 - cos(edgeAngle))).toFloat() else 0f
        val angle = Math.toRadians(SIDE_ANGLE_DEGREES.toDouble()) + edgeAngle
        val half = SIDE.width / 2
        // The inner edge sits a gap past the hinge, along the panel; the outer edge swings toward the viewer.
        val reach = GAP + half
        val x = side * (hingeX + reach * cos(angle).toFloat())
        val z = hingeZ - reach * sin(angle).toFloat()
        // Left panel: outer (left) edge toward the viewer, so its right edge turns away: negative yaw.
        return LocalPose(x, 0f, z, side * Math.toDegrees(angle).toFloat())
    }

    /**
     * How far the farthest corner of any panel is from the sphere's centre (the viewer) with the screen at
     * [distance] metres. The pointer must reach at least this far (issue #31). The curved screen's own corners
     * come toward the viewer, so the flat one's stand for both.
     */
    fun farthestCorner(distance: Float, curved: Boolean = false): Float = PanelId.entries.maxOf { id ->
        val p = pose(id, curved)
        val s = size(id)
        val z = if (id == PanelId.SCREEN_UI || id == PanelId.SCREEN_VIDEO) 0f else p.z
        val yaw = Math.toRadians(p.yawDegrees.toDouble())
        listOf(-1f, 1f).maxOf { side ->
            // Positive yaw brings the right edge toward the viewer (-Z), as in [edges].
            val x = p.x + side * s.width / 2 * cos(yaw).toFloat()
            val depth = distance + z - side * s.width / 2 * sin(yaw).toFloat()
            listOf(-1f, 1f).maxOf { v -> val y = p.y + v * s.height / 2; sqrt(x * x + y * y + depth * depth) }
        }
    }

    /** The two vertical edges of a panel at [pose], as (x, z) pairs, left edge first. For tests. */
    fun edges(id: PanelId, curved: Boolean = false): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val p = pose(id, curved)
        val half = size(id).width / 2
        val yaw = Math.toRadians(p.yawDegrees.toDouble())
        // Positive yaw brings the right edge toward the viewer (-Z).
        val dx = half * cos(yaw).toFloat()
        val dz = -half * sin(yaw).toFloat()
        return (p.x - dx to p.z - dz) to (p.x + dx to p.z + dz)
    }
}

/**
 * Which panels show in each state (`03-architecture.md` 6.3). The screen's page and the video share one place.
 * The page stands in for the video until its first frame, and otherwise shows with it only as an overlay.
 */
object PanelVisibility {
    /**
     * [videoReady] is false until the current video's first frame is drawn. Until then the screen UI (a loading
     * page) stands in for the video panel, whose surface still holds the previous video's last frame.
     */
    fun visible(
        state: AppState, videoReady: Boolean, transportPeek: Boolean = false, topWithTransport: Boolean = false,
        /** A dialog is open over the screen (the sleep timer's, issue #29). */
        dialog: Boolean = false,
        /** The sleep timer is going off (issue #29): its icon in the top bar has to be within reach. */
        alarm: Boolean = false,
    ): Set<PanelId> {
        var v = visible(state)
        // A seek with the menus hidden shows the transport bar alone for a moment, as a seek readout (P5-2).
        if (state is AppState.Watching && transportPeek) v = v + PanelId.TRANSPORT
        // Issue #26, a setting: wherever the progress bar shows, the top bar shows with it.
        if (topWithTransport && PanelId.TRANSPORT in v) v = v + PanelId.TOP
        if (state is AppState.Watching && alarm) v = v + PanelId.TOP
        if (state is AppState.Watching && !videoReady && PanelId.SCREEN_VIDEO in v) v = v - PanelId.SCREEN_VIDEO + PanelId.SCREEN_UI
        // Something drawn over the playing video (Settings, issue #30; the sleep timer's dialog, issue #29):
        // the screen's page shows in front of the picture, see-through round its cards, and the video plays
        // on behind it. The top bar stays, to go back by. The transport panel goes meanwhile: it floats in
        // front of the screen and is far taller than its bar, so it would take the pointer from the page.
        if (state is AppState.Watching && (state.overlay != null || dialog)) v = v + PanelId.SCREEN_UI + PanelId.TOP - PanelId.TRANSPORT
        // Pages over the video (issue #47) look like browsing: the left menu to go elsewhere by, no Up next.
        if (state is AppState.Watching && state.overlay != null) v = v + PanelId.LEFT - PanelId.RIGHT
        return v
    }

    fun visible(state: AppState): Set<PanelId> = when (state) {
        // Sign-in is drawn on the screen UI. The top bar's buttons mean nothing until signed in.
        is AppState.SignedOut -> setOf(PanelId.SCREEN_UI)
        is AppState.Browsing -> setOf(PanelId.SCREEN_UI, PanelId.LEFT, PanelId.TOP)
        is AppState.Watching ->
            if (state.menusVisible) setOf(PanelId.SCREEN_VIDEO, PanelId.LEFT, PanelId.RIGHT, PanelId.TOP, PanelId.TRANSPORT)
            else setOf(PanelId.SCREEN_VIDEO)
    }
}
