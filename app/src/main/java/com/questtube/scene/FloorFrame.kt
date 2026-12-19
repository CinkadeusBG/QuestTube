package com.questtube.scene

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Your floor setting (issue #19: "I use the app primarily laying down"): how far the floor is raised or
 * lowered, and how far it is tilted. Tilt turns the floor about a level line under the screen, square to
 * the line from you to the screen; positive raises the far side (beyond the screen) and lowers the side
 * you are on. Height moves it up and down, measured at that line. 0 and 0 is the real floor.
 */
data class FloorAdjust(val heightMeters: Float = 0f, val tiltDegrees: Float = 0f) {
    fun clamped() = FloorAdjust(
        ((heightMeters.coerceIn(-MAX_HEIGHT, MAX_HEIGHT)) * 100).roundToInt() / 100f,
        tiltDegrees.coerceIn(-MAX_TILT, MAX_TILT).roundToInt().toFloat(),
    )

    fun raised(steps: Int) = copy(heightMeters = heightMeters + steps * HEIGHT_STEP).clamped()
    fun tilted(steps: Int) = copy(tiltDegrees = tiltDegrees + steps * TILT_STEP).clamped()

    val isLevel: Boolean get() = heightMeters == 0f && tiltDegrees == 0f

    /** "+0.30 m", "-1.20 m", "0 m". */
    val heightLabel: String get() = if (heightMeters == 0f) "0 m" else "%+.2f m".format(heightMeters)
    /** "+10°", "-25°", "0°". */
    val tiltLabel: String get() = if (tiltDegrees == 0f) "0°" else "%+d°".format(tiltDegrees.roundToInt())

    companion object {
        const val HEIGHT_STEP = 0.1f
        const val MAX_HEIGHT = 2f
        const val TILT_STEP = 5f
        /** As far as the screen itself can be pitched up (GrabDrag: -30° to 60°). */
        const val MAX_TILT = 60f
    }
}

/** A point or direction in the app's world: x right, y up, z ahead (the screen at yaw 0 is at +z). */
data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = V3(x * s, y * s, z * s)
    infix fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length: Float get() = sqrt(dot(this))
    fun normalized(): V3 = length.let { if (it < 1e-6f) this else this * (1f / it) }

    companion object {
        val UP = V3(0f, 1f, 0f)
        val AHEAD = V3(0f, 0f, 1f)
    }
}

/**
 * Where the floor is for a [FloorAdjust] (issue #19): its origin and its turn, a rotation of [angleRadians]
 * about [axis] (right-hand rule) that takes the level floor to the tilted one. Pure, so it is tested on the PC.
 */
class FloorFrame(val origin: V3, val axis: V3, val angleRadians: Float) {
    /** [v] turned as the floor is turned (Rodrigues). */
    fun rotate(v: V3): V3 = rodrigues(v, angleRadians)

    /** [v] in the floor's own axes: the inverse turn. */
    fun unrotate(v: V3): V3 = rodrigues(v, -angleRadians)

    /** A world point in the floor's own space: y is its height above the floor. */
    fun toLocal(p: V3): V3 = unrotate(p - origin)

    /** The floor's up direction in the world. */
    val up: V3 get() = rotate(V3.UP)

    /** The turn as a unit quaternion: w, x, y, z. */
    fun quaternion(): FloatArray {
        val h = angleRadians / 2
        val s = sin(h)
        return floatArrayOf(cos(h), axis.x * s, axis.y * s, axis.z * s)
    }

    private fun rodrigues(v: V3, a: Float): V3 {
        val c = cos(a)
        val s = sin(a)
        return v * c + (axis cross v) * s + axis * ((axis dot v) * (1 - c))
    }

    companion object {
        /**
         * The floor for [adjust], with the screen's centre at [screen] and the viewer at the world's origin.
         * Level, the frame is the real floor moved up by the height: the origin straight up from the world's.
         */
        fun of(screen: V3, adjust: FloorAdjust): FloorFrame {
            val flat = V3(screen.x, 0f, screen.z)
            // Toward the screen, level. A screen straight overhead gives no direction: use straight ahead.
            val ahead = if (flat.length < 1e-3f) V3.AHEAD else flat.normalized()
            // Turning about (ahead x up) by +a lifts what lies ahead: (ahead x up) x ahead = up.
            val axis = (ahead cross V3.UP).normalized()
            val angle = Math.toRadians(adjust.tiltDegrees.toDouble()).toFloat()
            val pivot = V3(flat.x, adjust.heightMeters, flat.z)
            // The world origin's point on the raised floor, turned about the pivot with the rest of it.
            val turned = FloorFrame(V3(0f, 0f, 0f), axis, angle).rotate(V3(0f, adjust.heightMeters, 0f) - pivot)
            return FloorFrame(pivot + turned, axis, angle)
        }

        /**
         * The lowest point of a flat screen [width] by [height] metres, centred at [centre] with [right] and
         * [up] directions, as a height above this floor (issue #10, now for a moved floor too).
         */
        fun FloorFrame.lowestAbove(centre: V3, right: V3, up: V3, width: Float, height: Float): Float {
            val c = toLocal(centre)
            val r = unrotate(right)
            val u = unrotate(up)
            return c.y - abs(r.y) * width / 2 - abs(u.y) * height / 2
        }
    }
}
