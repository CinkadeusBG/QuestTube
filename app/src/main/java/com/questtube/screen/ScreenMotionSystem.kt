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
 */
class ScreenMotionSystem(private val rig: ScreenRig, private val prefs: SharedPreferences) : SystemBase() {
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

    override fun execute() {
        val now = SystemClock.uptimeMillis()
        val frame = if (lastFrame == 0L) 0L else (now - lastFrame).coerceAtMost(100L)
        lastFrame = now
        val d = depth
        if (d != 0 && ListFocus.isOverList()) {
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
        if (pose != applied) apply()
    }

    fun reset() {
        depth = 0
        pose = RigPose.DEFAULT
        save()
        Log.i(tag, "screen reset to straight ahead at ${pose.distance} m")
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
            Transform(Pose(Vector3(x, y, z), Quaternion(pitch = -pose.pitchDegrees, yaw = ScreenRig.YAW_SIGN * pose.yawDegrees, roll = 0f))),
        )
    }

    private fun load() = RigPose(
        distance = prefs.getFloat(KEY_DISTANCE, RigPose.DEFAULT.distance),
        yawDegrees = prefs.getFloat(KEY_YAW, 0f),
        pitchDegrees = prefs.getFloat(KEY_PITCH, 0f),
    ).let { it.withDistance(it.distance) }

    private fun save() {
        prefs.edit().putFloat(KEY_DISTANCE, pose.distance).putFloat(KEY_YAW, pose.yawDegrees).putFloat(KEY_PITCH, pose.pitchDegrees).apply()
    }

    private companion object {
        const val LIST_SPEED_PX = 1600f
        const val KEY_DISTANCE = "screen_distance"
        const val KEY_YAW = "screen_yaw"
        const val KEY_PITCH = "screen_pitch"
    }
}
