package com.questtube.screen

import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Where the screen rig is: a point on a sphere around the viewer (`03-architecture.md` 6.4). [distance]
 * comes from the stick; [yawDegrees] and [pitchDegrees] from a grab (P3-9). The rig always faces the
 * sphere's centre. Pure, so it is tested on the PC.
 */
data class RigPose(
    val distance: Float = ScreenPlacement.DISTANCE_METERS,
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
) {
    /** Rig centre in world space. Yaw 0 and pitch 0 is straight ahead, [CENTER_HEIGHT] up. */
    fun position(): Triple<Float, Float, Float> {
        val yaw = Math.toRadians(yawDegrees.toDouble())
        val pitch = Math.toRadians(pitchDegrees.toDouble())
        return Triple(
            (distance * sin(yaw) * cos(pitch)).toFloat(),
            CENTER_HEIGHT + (distance * sin(pitch)).toFloat(),
            (distance * cos(yaw) * cos(pitch)).toFloat(),
        )
    }

    fun withDistance(d: Float) = copy(distance = d.coerceIn(MIN_DISTANCE, MAX_DISTANCE))

    companion object {
        val DEFAULT = RigPose()
        const val CENTER_HEIGHT = ScreenPlacement.CENTER_HEIGHT_METERS
        const val MIN_DISTANCE = ScreenPlacement.MIN_DISTANCE_METERS
        const val MAX_DISTANCE = ScreenPlacement.MAX_DISTANCE_METERS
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
