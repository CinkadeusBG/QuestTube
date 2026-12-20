package com.questtube.screen

import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.SystemBase
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Transform
import com.questtube.QuestLog
import com.questtube.input.ListFocus

/**
 * Moves the screen rig (`03-architecture.md` 6.4). The stick's forward/back axis sets [depth]; each frame
 * the rig travels toward or away from you. The pose is saved when the stick is released, so it survives
 * a restart. [reset] puts it back straight ahead at the default distance.
 *
 * [viewer] is where your head is now, or null when the headset does not know. A grab and [reset] describe
 * the screen about that point, so it faces you wherever you sit or lie (issue #32).
 */
class ScreenMotionSystem(
    private val rig: ScreenRig,
    private val prefs: SharedPreferences,
    private val viewer: () -> Vector3? = { null },
) : SystemBase() {
    private val tag = QuestLog.tag("Screen")
    private val motion = DistanceMotion()
    private var lastFrame = 0L
    private var moving = false
    private var listHeldMs = 0L

    var pose: RigPose = load()
        private set

    /** -1 pull back (closer), +1 push forward (farther), 0 released. Set from the input system. */
    @Volatile var depth = 0

    private var applied: RigPose? = null

    private val grab = GrabDrag()
    private var grip = false
    private var aim = Aim(0f, 0f)
    private var onScreen = false

    /** True while grip holds the screen. */
    val holding: Boolean get() = grab.holding

    /**
     * The grab's input, each frame on the frame thread: grip held, and the controller's position and
     * forward direction in world space. Whether it points at the screen is worked out here.
     */
    fun grabInput(grip: Boolean, ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float) {
        this.grip = grip
        aim = Aim.of(dx, dy, dz)
        onScreen = GrabDrag.hitsScreen(ox, oy, oz, dx, dy, dz, pose, ScreenPlacement.WIDTH_METERS / 2, ScreenPlacement.HEIGHT_METERS / 2)
    }

    /**
     * Debug: a whole grab without a controller. Press on the screen, turn past the dead zone, turn by
     * [yaw] and [pitch] degrees, release. Runs the same [GrabDrag] the controller does.
     */
    fun debugDrag(yaw: Float, pitch: Float): RigPose {
        val g = GrabDrag()
        val start = Aim(pose.yawDegrees, pose.pitchDegrees)
        val past = Aim(start.yawDegrees + 5f, start.pitchDegrees)
        g.update(true, true, start, pose)
        // As the real grab: passing the dead zone describes the screen about your head.
        (g.update(true, true, past, pose, ::aboutHead) as? GrabDrag.Result.Move)?.let { pose = it.pose }
        val r = g.update(true, true, Aim(past.yawDegrees + yaw, past.pitchDegrees + pitch), pose)
        if (r is GrabDrag.Result.Move) pose = r.pose
        g.update(false, true, past, pose)
        save()
        Log.i(tag, "debug drag: ${describe()} saved")
        return pose
    }

    /** Your head, if the headset knows where it is. Before tracking starts it reports the room's origin. */
    private fun head(): Vector3? = viewer()?.takeIf { it.x != 0f || it.y != 0f || it.z != 0f }

    /** [p] described about your head as it is now (issue #32); unchanged when the head is not known. */
    private fun aboutHead(p: RigPose): RigPose = head()?.let { p.recentredOn(it.x, it.y, it.z) } ?: p

    /**
     * Debug: degrees between the screen's facing direction (local -Z, rotated by the rig's actual transform)
     * and the direction from the screen to your head as it is now (to the sphere's centre when the head is not
     * known). Near 0 means the screen faces you; the tilt setting shows here as itself.
     */
    fun facingErrorDegrees(): Float {
        val t = rig.rig.getComponent<Transform>().transform
        val f = t.q.times(Vector3(0f, 0f, -1f))
        val c = head() ?: Vector3(pose.centreX, pose.centreY, pose.centreZ)
        val back = Vector3(c.x - t.t.x, c.y - t.t.y, c.z - t.t.z)
        val len = kotlin.math.sqrt(back.x * back.x + back.y * back.y + back.z * back.z)
        val flen = kotlin.math.sqrt(f.x * f.x + f.y * f.y + f.z * f.z)
        val dot = ((f.x * back.x + f.y * back.y + f.z * back.z) / (len * flen)).coerceIn(-1f, 1f)
        return Math.toDegrees(kotlin.math.acos(dot).toDouble()).toFloat()
    }

    fun describe() = "screen ${"%.2f".format(pose.distance)} m, yaw ${"%.1f".format(pose.yawDegrees)}, pitch ${"%.1f".format(pose.pitchDegrees)}, " +
        "tilt ${"%.0f".format(pose.tiltDegrees)}, about ${"%.2f, %.2f, %.2f".format(pose.centreX, pose.centreY, pose.centreZ)}"

    override fun execute() {
        val now = SystemClock.uptimeMillis()
        val frame = if (lastFrame == 0L) 0L else (now - lastFrame).coerceAtMost(100L)
        lastFrame = now
        when (val r = grab.update(grip, onScreen, aim, pose, ::aboutHead)) {
            is GrabDrag.Result.Move -> pose = r.pose
            GrabDrag.Result.Released -> { save(); Log.i(tag, "grab released: ${describe()} saved") }
            GrabDrag.Result.None -> {}
        }
        val d = depth
        // While grabbed, the axis always moves the screen (`03-architecture.md` 6.4).
        if (d != 0 && !grab.holding && ListFocus.isOverList()) {
            // D6: over a list the axis scrolls it. Pull back (-1) shows what is further down.
            listHeldMs += frame
            val t = minOf(1f, listHeldMs / 300f)
            val speed = LIST_SPEED_PX * maxOf(0.15f, t * t * (3 - 2 * t))
            ListFocus.scroll(-d * speed * frame / 1000f)
        } else if (d != 0) {
            listHeldMs = 0
            moving = true
            pose = pose.withDistance(motion.step(pose.distance, d, frame))
        } else {
            listHeldMs = 0
            motion.step(pose.distance, 0, frame)
            if (moving) { moving = false; save(); Log.i(tag, "distance ${"%.2f".format(pose.distance)} m saved") }
        }
        // A sideways list under the pointer (a channel's playlists row): left/right scroll it, eased like the rest.
        val s = sideways
        if (s != 0 && ListFocus.isOverSidewaysList()) {
            sideHeldMs += frame
            val t = minOf(1f, sideHeldMs / 300f)
            ListFocus.scrollSideways(s * LIST_SPEED_PX * maxOf(0.15f, t * t * (3 - 2 * t)) * frame / 1000f)
        } else sideHeldMs = 0
        if (pose != applied) apply()
    }

    /** Left/right held over a sideways list: -1, 0 or +1. */
    @Volatile var sideways = 0
    private var sideHeldMs = 0L

    /**
     * Recenter: the screen goes back to its first place in the room, straight ahead, and faces your head
     * where it is now, not a point 1.5 m up (issue #32). The tilt setting is kept.
     */
    fun reset() {
        depth = 0
        pose = aboutHead(RigPose.DEFAULT.withTilt(pose.tiltDegrees))
        save()
        Log.i(tag, "screen reset to straight ahead: ${describe()}")
    }

    /** Issue #32's setting: the screen's face turned up (positive) or down from facing you. Saved at once. */
    fun setTilt(degrees: Float) {
        pose = pose.withTilt(degrees)
        save()
        Log.i(tag, "screen tilt ${pose.tiltDegrees}")
    }

    /** Debug and P3-9: set the pose directly, saved at once. */
    fun set(p: RigPose) {
        pose = p.withDistance(p.distance)
        save()
    }

    private fun apply() {
        applied = pose
        val (x, y, z) = pose.position()
        // Turn with the direction so the screen keeps facing the viewer. Yaw sign as in ScreenRig.
        rig.rig.setComponent(
            Transform(Pose(Vector3(x, y, z), Quaternion(pitch = -pose.facingPitchDegrees, yaw = ScreenRig.YAW_SIGN * pose.yawDegrees, roll = 0f))),
        )
    }

    private fun load() = RigPose(
        distance = prefs.getFloat(KEY_DISTANCE, RigPose.DEFAULT.distance),
        yawDegrees = prefs.getFloat(KEY_YAW, 0f),
        pitchDegrees = prefs.getFloat(KEY_PITCH, 0f),
        // A pose saved before issue #32 has no centre: it was about the old fixed point.
        centreX = prefs.getFloat(KEY_CENTRE_X, RigPose.DEFAULT.centreX),
        centreY = prefs.getFloat(KEY_CENTRE_Y, RigPose.DEFAULT.centreY),
        centreZ = prefs.getFloat(KEY_CENTRE_Z, RigPose.DEFAULT.centreZ),
    ).let { it.withDistance(it.distance).withTilt(prefs.getFloat(KEY_TILT, 0f)) }

    private fun save() {
        prefs.edit().putFloat(KEY_DISTANCE, pose.distance).putFloat(KEY_YAW, pose.yawDegrees).putFloat(KEY_PITCH, pose.pitchDegrees)
            .putFloat(KEY_CENTRE_X, pose.centreX).putFloat(KEY_CENTRE_Y, pose.centreY).putFloat(KEY_CENTRE_Z, pose.centreZ)
            .putFloat(KEY_TILT, pose.tiltDegrees).apply()
    }

    private companion object {
        /** 1600 in P3-7; +10% after your Phase 4 check (17 Dec 2026); +15% more in issue #12 (18 Dec 2026). */
        const val LIST_SPEED_PX = 2024f
        const val KEY_DISTANCE = "screen_distance"
        const val KEY_YAW = "screen_yaw"
        const val KEY_PITCH = "screen_pitch"
        const val KEY_CENTRE_X = "screen_centre_x"
        const val KEY_CENTRE_Y = "screen_centre_y"
        const val KEY_CENTRE_Z = "screen_centre_z"
        const val KEY_TILT = "screen_tilt"
    }
}
