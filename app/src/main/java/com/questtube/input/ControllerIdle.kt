package com.questtube.input

import kotlin.math.acos
import kotlin.math.sqrt

/**
 * Issue #45: the controllers and the hands round them stop showing once they have been left alone for
 * [idleMs], and show again the moment one moves or a button is pressed. Pure: fed once a frame with what
 * the controllers are doing, it answers whether they should show.
 *
 * "Left alone" means no button clicked or held (resting a thumb on the stick or a button only touches it,
 * which does not count) and no controller moved more than [moveMeters] or turned more than [turnDegrees]
 * from where it came to rest. Hands shake a little even on a lap, so small movement is not movement.
 */
class ControllerIdle(
    private val idleMs: Long = IDLE_MS,
    private val moveMeters: Float = MOVE_METERS,
    private val turnDegrees: Float = TURN_DEGREES,
) {
    /** Where a controller is and which way it points (a unit vector). */
    data class Pose(val x: Float, val y: Float, val z: Float, val fx: Float, val fy: Float, val fz: Float)

    private val rest = HashMap<String, Pose>()
    private var lastActiveMs: Long? = null

    /** What the last [update] answered. */
    var visible = true
        private set

    /**
     * One frame: [pressed] is true while any button is clicked or held; [controllers] holds each controller
     * seen this frame by a name of its own. Returns whether they should show.
     */
    fun update(nowMs: Long, pressed: Boolean, controllers: Map<String, Pose>): Boolean {
        var active = pressed || lastActiveMs == null
        for ((name, pose) in controllers) {
            val r = rest[name]
            // A controller just picked up, or moved well away from where it rested, rests anew from here.
            if (r == null || moved(r, pose)) { rest[name] = pose; active = true }
        }
        if (active) lastActiveMs = nowMs
        visible = nowMs - (lastActiveMs ?: nowMs) < idleMs
        return visible
    }

    /** Shows them now, as if they had just moved: when the setting is turned off and on again, say. */
    fun wake(nowMs: Long) {
        lastActiveMs = nowMs
        rest.clear()
        visible = true
    }

    private fun moved(a: Pose, b: Pose): Boolean {
        val dx = a.x - b.x; val dy = a.y - b.y; val dz = a.z - b.z
        if (sqrt(dx * dx + dy * dy + dz * dz) > moveMeters) return true
        val la = sqrt(a.fx * a.fx + a.fy * a.fy + a.fz * a.fz)
        val lb = sqrt(b.fx * b.fx + b.fy * b.fy + b.fz * b.fz)
        if (la == 0f || lb == 0f) return false
        val cos = ((a.fx * b.fx + a.fy * b.fy + a.fz * b.fz) / (la * lb)).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cos).toDouble()) > turnDegrees
    }

    companion object {
        /** How long the controllers stay after the last movement or press. */
        const val IDLE_MS = 4_000L
        /** Movement smaller than this is a hand at rest, not a hand moving. */
        const val MOVE_METERS = 0.03f
        const val TURN_DEGREES = 8f
    }
}
