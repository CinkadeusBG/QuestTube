package com.questtube.screen

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where the screen rig is: a point on a sphere (`03-architecture.md` 6.4). [distance] comes from the stick;
 * [yawDegrees] and [pitchDegrees] from a grab (P3-9). The rig always faces the sphere's centre. Pure, so it
 * is tested on the PC.
 *
 * The centre ([centreX], [centreY], [centreZ]) is where your head was when you last grabbed or recentred the
 * screen (issue #32). Until then it is the old fixed point, [CENTER_HEIGHT] up at the room's origin, which is
 * above the head of anyone lying down: the screen then faced over them.
 */
data class RigPose(
    val distance: Float = ScreenPlacement.DISTANCE_METERS,
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val centreX: Float = 0f,
    val centreY: Float = CENTER_HEIGHT,
    val centreZ: Float = 0f,
    /**
     * Issue #32's setting: the screen turned about its own level axis, on top of facing the centre.
     * Positive turns its face up (the top edge away from you).
     */
    val tiltDegrees: Float = 0f,
) {
    /** Rig centre in world space. Yaw 0 and pitch 0 is straight ahead of the sphere's centre, level with it. */
    fun position(): Triple<Float, Float, Float> {
        val yaw = Math.toRadians(yawDegrees.toDouble())
        val pitch = Math.toRadians(pitchDegrees.toDouble())
        return Triple(
            centreX + (distance * sin(yaw) * cos(pitch)).toFloat(),
            centreY + (distance * sin(pitch)).toFloat(),
            centreZ + (distance * cos(yaw) * cos(pitch)).toFloat(),
        )
    }

    /**
     * The elevation the screen's face is square to: its own, less the tilt. A screen raised by 20° looks 20°
     * down; tilted up by 5° it looks 15° down, as a screen raised by 15° would.
     */
    val facingPitchDegrees: Float get() = pitchDegrees - tiltDegrees

    fun withDistance(d: Float) = copy(distance = d.coerceIn(MIN_DISTANCE, MAX_DISTANCE))

    fun withTilt(t: Float) = copy(tiltDegrees = t.coerceIn(-MAX_TILT, MAX_TILT))

    /**
     * The same place in the room, described about a new centre ([x], [y], [z]: your head). Nothing moves, but
     * the screen now faces that point, and a drag or the stick from here travels round it and toward it.
     * The place itself changes only when it is nearer or farther than the screen may go, or higher overhead.
     */
    fun recentredOn(x: Float, y: Float, z: Float): RigPose {
        val (px, py, pz) = position()
        val dx = px - x; val dy = py - y; val dz = pz - z
        val d = sqrt(dx * dx + dy * dy + dz * dz)
        // Standing where the screen is: there is no direction to it. Keep the one it had.
        if (d < 1e-3f) return copy(centreX = x, centreY = y, centreZ = z, distance = MIN_DISTANCE)
        val pitch = Math.toDegrees(asin((dy / d).toDouble().coerceIn(-1.0, 1.0))).toFloat()
        // Straight overhead or underfoot has no yaw of its own either.
        val yaw = if (dx * dx + dz * dz < 1e-6f) yawDegrees else Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        return copy(
            distance = d.coerceIn(MIN_DISTANCE, MAX_DISTANCE),
            yawDegrees = yaw,
            pitchDegrees = pitch.coerceIn(GrabDrag.MIN_PITCH, GrabDrag.MAX_PITCH),
            centreX = x, centreY = y, centreZ = z,
        )
    }

    companion object {
        val DEFAULT = RigPose()
        const val CENTER_HEIGHT = ScreenPlacement.CENTER_HEIGHT_METERS
        const val MIN_DISTANCE = ScreenPlacement.MIN_DISTANCE_METERS
        const val MAX_DISTANCE = ScreenPlacement.MAX_DISTANCE_METERS
        /** The tilt setting's reach and step, degrees. */
        const val MAX_TILT = 30f
        const val TILT_STEP = 2f
    }
}

/**
 * Screen distance on a digital stick: a fixed top speed reached over [easeMs] of holding, so a tap nudges
 * and a hold travels. Pull back (-1) brings the screen closer, push forward (+1) sends it away.
 */
class DistanceMotion(
    private val topSpeed: Float = 1.6f, // metres per second
    private val easeMs: Long = 400,
) {
    private var heldMs = 0L

    /** Advances [distance] by one frame of [frameMs] with the stick at [direction]. */
    fun step(distance: Float, direction: Int, frameMs: Long): Float {
        if (direction == 0) { heldMs = 0; return distance }
        heldMs += frameMs
        val t = min(1f, heldMs.toFloat() / easeMs)
        val ease = t * t * (3 - 2 * t) // smoothstep
        // Never stop dead at the start of a hold: a tap still moves a little.
        val speed = topSpeed * maxOf(0.08f, ease)
        val next = distance + direction * speed * frameMs / 1000f
        return next.coerceIn(RigPose.MIN_DISTANCE, RigPose.MAX_DISTANCE)
    }
}
