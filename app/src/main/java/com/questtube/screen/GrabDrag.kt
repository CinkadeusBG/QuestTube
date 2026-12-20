package com.questtube.screen

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A direction as the rig uses it: yaw 0 / pitch 0 is straight ahead (+Z), positive pitch is up. */
data class Aim(val yawDegrees: Float, val pitchDegrees: Float) {
    companion object {
        /** From a unit direction vector in world space. */
        fun of(x: Float, y: Float, z: Float): Aim = Aim(
            Math.toDegrees(atan2(x.toDouble(), z.toDouble())).toFloat(),
            Math.toDegrees(asin(y.toDouble().coerceIn(-1.0, 1.0))).toFloat(),
        )
    }
}

/**
 * Grab and drag with grip (`03-architecture.md` 6.4). Pure, so it is tested on the PC.
 *
 * A grab begins when grip goes down while the pointer is on the screen. It does nothing until the aim has
 * turned past [deadZoneDegrees], so a finger resting on the grip does not nudge the screen. From then on the
 * rig's yaw and pitch follow the aim's change one for one; its distance is left alone (the stick owns it).
 * Grip pressed while pointing elsewhere is ignored until it is released.
 *
 * As the drag starts, the pose is first described about your head where it is now ([update]'s `recentre`,
 * issue #32), so the screen travels round you and faces you, wherever you sit or lie.
 */
class GrabDrag(private val deadZoneDegrees: Float = 3f) {
    enum class Phase { IDLE, ARMED, DRAGGING, IGNORED }

    var phase = Phase.IDLE
        private set
    private var anchorAim = Aim(0f, 0f)
    private var anchorPose = RigPose.DEFAULT

    /** True while the screen is held, dead zone passed or not: the stick then always moves the screen. */
    val holding: Boolean get() = phase == Phase.ARMED || phase == Phase.DRAGGING

    sealed interface Result {
        data object None : Result
        data class Move(val pose: RigPose) : Result
        /** Grip let go after a drag: the pose should be saved. */
        data object Released : Result
    }

    /**
     * [recentre] is asked once, as the dead zone is passed: it returns [pose] described about the viewer's head
     * (`RigPose.recentredOn`). The screen stays where it is and turns to face them; the drag goes on from there.
     */
    fun update(grip: Boolean, onScreen: Boolean, aim: Aim, pose: RigPose, recentre: (RigPose) -> RigPose = { it }): Result {
        when (phase) {
            Phase.IDLE -> if (grip) {
                if (onScreen) { phase = Phase.ARMED; anchorAim = aim } else phase = Phase.IGNORED
            }
            Phase.IGNORED -> if (!grip) phase = Phase.IDLE
            Phase.ARMED -> when {
                !grip -> phase = Phase.IDLE
                angle(aim, anchorAim) > deadZoneDegrees -> {
                    // Start from here, so passing the dead zone does not make the screen jump.
                    phase = Phase.DRAGGING; anchorAim = aim; anchorPose = recentre(pose)
                    if (anchorPose != pose) return Result.Move(anchorPose)
                }
            }
            Phase.DRAGGING -> {
                if (!grip) { phase = Phase.IDLE; return Result.Released }
                val yaw = wrap(anchorPose.yawDegrees + wrap(aim.yawDegrees - anchorAim.yawDegrees))
                val pitch = (anchorPose.pitchDegrees + aim.pitchDegrees - anchorAim.pitchDegrees).coerceIn(MIN_PITCH, MAX_PITCH)
                // Distance comes from the live pose: the stick may move it during the drag.
                return Result.Move(pose.copy(yawDegrees = yaw, pitchDegrees = pitch))
            }
        }
        return Result.None
    }

    companion object {
        /**
         * Keeps the screen out of the floor and short of straight overhead, where left and right lose their
         * meaning. 60° until issue #32: measured from a head lying down, not from 1.5 m up, the same place in
         * the room is higher, and someone lying back wants the screen well up.
         */
        const val MIN_PITCH = -30f
        const val MAX_PITCH = 80f

        fun wrap(deg: Float): Float { var d = deg % 360f; if (d > 180f) d -= 360f; if (d < -180f) d += 360f; return d }

        fun angle(a: Aim, b: Aim): Float =
            hypot(wrap(a.yawDegrees - b.yawDegrees) * cos(Math.toRadians(b.pitchDegrees.toDouble())).toFloat(), a.pitchDegrees - b.pitchDegrees)

        /**
         * Whether a ray from ([ox], [oy], [oz]) along ([dx], [dy], [dz]) hits the screen at [pose], within
         * [margin] metres of its edges. The curved screen is treated as flat; close enough for a grab.
         */
        fun hitsScreen(
            ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float,
            pose: RigPose, halfWidth: Float, halfHeight: Float, margin: Float = 0.1f,
        ): Boolean {
            val (px, py, pz) = pose.position()
            // The screen's own plane: square to its facing direction, which the tilt setting turns (issue #32).
            val yaw = Math.toRadians(pose.yawDegrees.toDouble()); val pitch = Math.toRadians(pose.facingPitchDegrees.toDouble())
            // n: the way the screen's back faces, away from the viewer. h and u lie in the screen's plane.
            val nx = (sin(yaw) * cos(pitch)).toFloat(); val ny = sin(pitch).toFloat(); val nz = (cos(yaw) * cos(pitch)).toFloat()
            val hx = cos(yaw).toFloat(); val hz = -sin(yaw).toFloat()
            val ux = (-sin(yaw) * sin(pitch)).toFloat(); val uy = cos(pitch).toFloat(); val uz = (-cos(yaw) * sin(pitch)).toFloat()
            val denom = dx * nx + dy * ny + dz * nz
            if (denom <= 1e-4f) return false // parallel, or pointing away from the screen
            val t = ((px - ox) * nx + (py - oy) * ny + (pz - oz) * nz) / denom
            if (t <= 0f) return false
            val rx = ox + t * dx - px; val ry = oy + t * dy - py; val rz = oz + t * dz - pz
            val lx = rx * hx + rz * hz
            val ly = rx * ux + ry * uy + rz * uz
            return abs(lx) <= halfWidth + margin && abs(ly) <= halfHeight + margin
        }
    }
}
