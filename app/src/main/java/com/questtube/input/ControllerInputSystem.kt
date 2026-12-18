package com.questtube.input

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.meta.spatial.core.Query
import com.meta.spatial.core.SystemBase
import com.meta.spatial.runtime.ButtonBits
import com.meta.spatial.toolkit.AvatarAttachment
import com.meta.spatial.toolkit.Controller
import com.questtube.QuestLog

/**
 * Reads the right controller every frame and sends [PlayerIntent]s to [dispatch] on the main thread.
 * Thumbstick left and right seek 10 s (see [StickInterpreter]); A is play/pause, on press.
 * The left controller is ignored for now; the architecture says it may mirror the right later.
 */
class ControllerInputSystem(private val dispatch: (PlayerIntent) -> Unit) : SystemBase() {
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

        for (event in stick.update(
            left = state and ButtonBits.ButtonThumbRL != 0,
            right = state and ButtonBits.ButtonThumbRR != 0,
            up = state and ButtonBits.ButtonThumbRU != 0,
            down = state and ButtonBits.ButtonThumbRD != 0,
            nowMs = SystemClock.uptimeMillis(),
        )) {
            when (event) {
                is StickEvent.Step -> send(PlayerIntent.Seek(event.direction))
                // No job until Phase 3 (D6). Logged so a headset check can see it was recognised.
                is StickEvent.Depth -> Log.i(tag, "depth axis ${event.direction}")
            }
        }

        val a = ButtonBits.ButtonA
        if (c.changedButtons and a != 0 && state and a != 0) send(PlayerIntent.TogglePause)
    }

    private fun send(intent: PlayerIntent) {
        if (Looper.myLooper() == Looper.getMainLooper()) dispatch(intent) else main.post { dispatch(intent) }
    }

    private companion object {
        /** The attachment type the SDK's own input system uses for the right controller (0.15.0). */
        const val RIGHT = "right_controller"
    }
}
