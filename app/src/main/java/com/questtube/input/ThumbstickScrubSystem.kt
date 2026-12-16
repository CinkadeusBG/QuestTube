package com.questtube.input

import com.meta.spatial.core.Entity
import com.meta.spatial.core.SystemBase
import com.meta.spatial.runtime.ButtonBits
import com.meta.spatial.toolkit.Controller
import com.meta.spatial.toolkit.PlayerBodyAttachmentSystem

/**
 * Reads controller thumbsticks and reports a seek direction.
 *
 * Spatial SDK 0.15 [Controller] exposes digital cardinal directions through
 * [ButtonBits]. It does not expose an analog stick vector. Right or up seeks
 * forward (`+1`). Left or down seeks backward (`-1`).
 *
 * [onScrub] runs on every frame a stick is deflected. The playback step should
 * multiply that direction by the frame time. A starting rate of about 8 seconds
 * of media per second of hold is a reasonable first tune, then call
 * [com.questtube.youtube.YouTubePlayerBridge.seekTo].
 */
class ThumbstickScrubSystem(
    private val playerBody: PlayerBodyAttachmentSystem,
    private val onScrub: (direction: Float) -> Unit,
) : SystemBase() {

    override fun execute() {
        val body = playerBody.tryGetLocalPlayerAvatarBody() ?: return
        val left = directionOf(body.leftHand)
        val right = directionOf(body.rightHand)
        val direction = when {
            left == 0f -> right
            right == 0f -> left
            left == right -> left
            else -> 0f
        }
        if (direction != 0f) {
            onScrub(direction)
        }
    }

    private fun directionOf(hand: Entity): Float {
        val controller = hand.tryGetComponent<Controller>() ?: return 0f
        if (!controller.isActive) return 0f

        val forward = controller.isDown(
            ButtonBits.ButtonThumbLR or
                ButtonBits.ButtonThumbRR or
                ButtonBits.ButtonThumbLU or
                ButtonBits.ButtonThumbRU,
        )
        val backward = controller.isDown(
            ButtonBits.ButtonThumbLL or
                ButtonBits.ButtonThumbRL or
                ButtonBits.ButtonThumbLD or
                ButtonBits.ButtonThumbRD,
        )
        return when {
            forward && !backward -> 1f
            backward && !forward -> -1f
            else -> 0f
        }
    }
}
