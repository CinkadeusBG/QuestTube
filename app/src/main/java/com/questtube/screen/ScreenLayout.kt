package com.questtube.screen

import com.questtube.state.AppState
import kotlin.math.cos
import kotlin.math.sin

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
    val SIDE = PanelSize(0.9f, 1.8f)
    val TOP = PanelSize(2.6f, 0.22f)
    val TRANSPORT = PanelSize(2.8f, 0.36f)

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

    fun pose(id: PanelId): LocalPose = when (id) {
        PanelId.SCREEN_UI, PanelId.SCREEN_VIDEO -> LocalPose(0f, 0f, 0f, 0f)
        PanelId.LEFT -> side(-1f)
        PanelId.RIGHT -> side(1f)
        PanelId.TOP -> LocalPose(0f, SCREEN.height / 2 + GAP + TOP.height / 2, 0f, 0f)
        PanelId.TRANSPORT -> LocalPose(0f, -SCREEN.height / 2 + TRANSPORT.height / 2 + 0.06f, -TRANSPORT_LIFT, 0f)
    }

    /** [side] is -1 for left, +1 for right. */
    private fun side(side: Float): LocalPose {
        val angle = Math.toRadians(SIDE_ANGLE_DEGREES.toDouble())
        val half = SIDE.width / 2
        val hinge = SCREEN.width / 2 + GAP
        // The inner edge stays on the hinge; the panel swings its outer edge toward the viewer.
        val x = side * (hinge + half * cos(angle).toFloat())
        val z = -half * sin(angle).toFloat()
        // Left panel: outer (left) edge toward the viewer, so its right edge turns away: negative yaw.
        return LocalPose(x, 0f, z, side * SIDE_ANGLE_DEGREES)
    }

    /** The two vertical edges of a panel at [pose], as (x, z) pairs, left edge first. For tests. */
    fun edges(id: PanelId): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val p = pose(id)
        val half = size(id).width / 2
        val yaw = Math.toRadians(p.yawDegrees.toDouble())
        // Positive yaw brings the right edge toward the viewer (-Z).
        val dx = half * cos(yaw).toFloat()
        val dz = -half * sin(yaw).toFloat()
        return (p.x - dx to p.z - dz) to (p.x + dx to p.z + dz)
    }
}

/** Which panels show in each state (`03-architecture.md` 6.3). */
object PanelVisibility {
    fun visible(state: AppState): Set<PanelId> = when (state) {
        // Sign-in is drawn on the screen UI. The top bar's buttons mean nothing until signed in.
        is AppState.SignedOut -> setOf(PanelId.SCREEN_UI)
        is AppState.Browsing -> setOf(PanelId.SCREEN_UI, PanelId.LEFT, PanelId.TOP)
        is AppState.Watching ->
            if (state.menusVisible) setOf(PanelId.SCREEN_VIDEO, PanelId.LEFT, PanelId.RIGHT, PanelId.TOP, PanelId.TRANSPORT)
            else setOf(PanelId.SCREEN_VIDEO)
    }
}
