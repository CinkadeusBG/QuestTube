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
import com.meta.spatial.toolkit.Controller
import com.meta.spatial.toolkit.Transform
import com.questtube.QuestLog

/**
 * Reads the right controller every frame and sends [PlayerIntent]s to [dispatch] on the main thread.
 * Thumbstick left and right seek 10 s (see [StickInterpreter]); A is play/pause, on press.
 * The left controller is ignored for now; the architecture says it may mirror the right later.
 */
class ControllerInputSystem(
    private val dispatch: (PlayerIntent) -> Unit,
    /** The forward/back axis: -1, 0 or +1. Called on the frame thread. D6: lists will claim it in P3-7. */
    private val onDepth: (Int) -> Unit = {},
    /** B, interpreted: a short press or a hold. Delivered on the main thread. */
    private val onB: (BButton.Event) -> Unit = {},
    /** Grip held, and the controller's pose, every frame on the frame thread (the grab, P3-9). */
    private val onGrip: (Boolean, Pose) -> Unit = { _, _ -> },
    /** The index trigger, on press, on the main thread. A click on a panel is the SDK's job; this is the rest. */
    private val onTrigger: () -> Unit = {},
) : SystemBase() {
    /** The right controller's last pose, for the debug `ctrl` command. */
    @Volatile var lastPose: Pose? = null
        private set

    private val b = BButton()
    private val tag = QuestLog.tag("Input")
    private val stick = StickInterpreter()
    private val main = Handler(Looper.getMainLooper())
    private var seenRight = false

    override fun execute() {
        val right = Query.where { has(Controller.id, AvatarAttachment.id) }.eval()
            .firstOrNull { it.getComponent<AvatarAttachment>().type == RIGHT } ?: return
        val c = right.getComponent<Controller>()
        if (!c.isActive) return
        if (!seenRight) { seenRight = true; Log.i(tag, "right controller active") }
        val state = c.buttonState
        val pose = right.getComponent<Transform>().transform
        lastPose = pose
        onGrip(state and ButtonBits.ButtonSqueezeR != 0, pose)

        for (event in stick.update(
            left = state and ButtonBits.ButtonThumbRL != 0,
            right = state and ButtonBits.ButtonThumbRR != 0,
            up = state and ButtonBits.ButtonThumbRU != 0,
            down = state and ButtonBits.ButtonThumbRD != 0,
            nowMs = SystemClock.uptimeMillis(),
        )) {
            when (event) {
                is StickEvent.Step -> send(PlayerIntent.Seek(event.direction))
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

    private fun send(intent: PlayerIntent) {
        if (Looper.myLooper() == Looper.getMainLooper()) dispatch(intent) else main.post { dispatch(intent) }
    }

    private companion object {
        /** The attachment type the SDK's own input system uses for the right controller (0.15.0). */
        const val RIGHT = "right_controller"
    }
}
