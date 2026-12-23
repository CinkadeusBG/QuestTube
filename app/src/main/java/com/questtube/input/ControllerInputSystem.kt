package com.questtube.input

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Query
import com.meta.spatial.core.SystemBase
import com.meta.spatial.runtime.ButtonBits
import com.meta.spatial.toolkit.AvatarAttachment
import com.meta.spatial.toolkit.AvatarSystem
import com.meta.spatial.toolkit.Controller
import com.meta.spatial.toolkit.Transform
import com.questtube.QuestLog

/**
 * Reads the right controller every frame and sends [PlayerIntent]s to [dispatch] on the main thread.
 * Thumbstick left and right seek 10 s (see [StickInterpreter]), or skip to the previous or next video
 * while a Short plays; A is play/pause, on press.
 * The left controller is ignored for now; the architecture says it may mirror the right later.
 */
class ControllerInputSystem(
    private val dispatch: (PlayerIntent) -> Unit,
    /** The forward/back axis: -1, 0 or +1. Called on the frame thread. D6: lists will claim it in P3-7. */
    private val onDepth: (Int) -> Unit = {},
    /** Left/right held over a sideways list: -1, 0 or +1, every frame on the frame thread. */
    private val onSideways: (Int) -> Unit = {},
    /** B, interpreted: a short press or a hold. Delivered on the main thread. */
    private val onB: (BButton.Event) -> Unit = {},
    /** Grip held, and the controller's pose, every frame on the frame thread (the grab, P3-9). */
    private val onGrip: (Boolean, Pose) -> Unit = { _, _ -> },
    /** The index trigger, on press, on the main thread. A click on a panel is the SDK's job; this is the rest. */
    private val onTrigger: () -> Unit = {},
    /**
     * True while the video is a Short: left and right then skip to the previous or next video instead of
     * seeking. Read on the frame thread.
     */
    private val skipMode: () -> Boolean = { false },
    /** A push of the stick in skip mode: -1 previous, +1 next. Once per push, on the main thread. */
    private val onSkip: (Int) -> Unit = {},
    /** Issue #45: hide the controllers and hands once they are left alone ([ControllerIdle]). Read every frame. */
    private val hideWhenIdle: () -> Boolean = { false },
) : SystemBase() {
    /** The right controller's last pose, for the debug `ctrl` command. */
    @Volatile var lastPose: Pose? = null
        private set

    private val b = BButton()
    private val tag = QuestLog.tag("Input")
    private val stick = StickInterpreter()
    private val main = Handler(Looper.getMainLooper())
    private var seenRight = false
    private val idle = ControllerIdle()
    private var shown = true

    /** Whether the controllers and hands are drawn now (issue #45), for the debug `controllers` command. */
    val controllersShown: Boolean get() = shown

    override fun execute() {
        val all = Query.where { has(Controller.id, AvatarAttachment.id) }.eval().toList()
        showOrHide(all)
        val right = all.firstOrNull { it.getComponent<AvatarAttachment>().type == RIGHT } ?: return
        val c = right.getComponent<Controller>()
        if (!c.isActive) return
        if (!seenRight) { seenRight = true; Log.i(tag, "right controller active") }
        val state = c.buttonState
        val pose = right.getComponent<Transform>().transform
        lastPose = pose
        onGrip(state and ButtonBits.ButtonSqueezeR != 0, pose)

        val stickLeft = state and ButtonBits.ButtonThumbRL != 0
        val stickRight = state and ButtonBits.ButtonThumbRR != 0
        // Over a sideways list (a channel's playlists row), left/right scroll it, held, and seek nothing.
        val overRow = ListFocus.isOverSidewaysList()
        onSideways(if (overRow) (if (stickRight) 1 else 0) - (if (stickLeft) 1 else 0) else 0)

        for (event in stick.update(
            left = stickLeft,
            right = stickRight,
            up = state and ButtonBits.ButtonThumbRU != 0,
            down = state and ButtonBits.ButtonThumbRD != 0,
            nowMs = SystemClock.uptimeMillis(),
        )) {
            when (event) {
                is StickEvent.Step ->
                    if (overRow) Unit
                    else if (skipMode()) {
                        // One push, one video. Held down, the stick must not run through the feed: every
                        // skip is a request to YouTube.
                        if (!event.repeat) {
                            Log.i(tag, "stick ${event.direction} skips")
                            if (Looper.myLooper() == Looper.getMainLooper()) onSkip(event.direction) else main.post { onSkip(event.direction) }
                        }
                    } else send(PlayerIntent.Seek(event.direction))
                is StickEvent.Depth -> { onDepth(event.direction); Log.i(tag, "depth axis ${event.direction}") }
            }
        }

        b.update(state and ButtonBits.ButtonB != 0, SystemClock.uptimeMillis())?.let { e ->
            Log.i(tag, "B $e")
            if (Looper.myLooper() == Looper.getMainLooper()) onB(e) else main.post { onB(e) }
        }

        val a = ButtonBits.ButtonA
        if (c.changedButtons and a != 0 && state and a != 0) send(PlayerIntent.TogglePause)

        val t = ButtonBits.ButtonTriggerR
        if (c.changedButtons and t != 0 && state and t != 0) {
            if (Looper.myLooper() == Looper.getMainLooper()) onTrigger() else main.post { onTrigger() }
        }
    }

    /** Issue #45: tells the SDK's AvatarSystem to draw the controllers and hands, or not, when that changes. */
    private fun showOrHide(all: List<com.meta.spatial.core.Entity>) {
        val now = SystemClock.uptimeMillis()
        val want = if (!hideWhenIdle()) {
            idle.wake(now)
            true
        } else {
            var pressed = false
            val poses = HashMap<String, ControllerIdle.Pose>()
            for (e in all) {
                val c = e.getComponent<Controller>()
                if (!c.isActive) continue
                if (c.buttonState and ButtonBits.AllButtonClickMask != 0) pressed = true
                val p = e.getComponent<Transform>().transform
                val f = p.forward()
                poses[e.getComponent<AvatarAttachment>().type] = ControllerIdle.Pose(p.t.x, p.t.y, p.t.z, f.x, f.y, f.z)
            }
            idle.update(now, pressed, poses)
        }
        if (want == shown) return
        val avatars = systemManager.tryFindSystem<AvatarSystem>() ?: return
        avatars.setShowControllers(want)
        avatars.setShowHands(want)
        shown = want
        Log.i(tag, if (want) "controllers shown" else "controllers hidden: left alone ${ControllerIdle.IDLE_MS / 1000} s")
    }

    private fun send(intent: PlayerIntent) {
        if (Looper.myLooper() == Looper.getMainLooper()) dispatch(intent) else main.post { dispatch(intent) }
    }

    private companion object {
        /** The attachment type the SDK's own input system uses for the right controller (0.15.0). */
        const val RIGHT = "right_controller"
    }
}
