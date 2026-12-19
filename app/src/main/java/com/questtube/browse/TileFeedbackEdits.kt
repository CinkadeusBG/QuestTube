package com.questtube.browse

import androidx.compose.runtime.mutableStateOf
import com.questtube.youtube.feeds.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the "Hide" dialog asks YouTube for. */
enum class HideKind { NOT_INTERESTED, CHANNEL }

/** The "Hide" dialog for one video tile (issues #20, #21). */
data class HideDialog(
    val video: VideoItem,
    /** "Don't recommend channel" was pressed once; the dialog asks to confirm. */
    val confirmingChannel: Boolean = false,
    /** The write in flight, if any. */
    val pending: HideKind? = null,
    val notice: String? = null,
)

/**
 * "Not interested" and "Don't recommend channel" on a video tile (issues #20, #21). The dialog opens with
 * no request. A press reads the tile's menu when the tile only names it (one `get_panel`), then sends the
 * one `feedback` write. "Don't recommend channel" asks once more first, as YouTube's own TV app does,
 * because neither can be taken back from the app. Nothing is retried; a press while a write is in flight
 * is ignored.
 */
class TileFeedbackEdits(
    private val scope: CoroutineScope,
    private val actions: () -> com.questtube.youtube.actions.YouTubeActions,
    private val log: (String) -> Unit,
    /** YouTube took it: the video (or its channel's videos) should leave the pages. */
    private val onDone: (VideoItem, HideKind) -> Unit,
    private val onError: (Exception) -> Unit,
) {
    val dialog = mutableStateOf<HideDialog?>(null)

    fun open(video: VideoItem) {
        if (video.feedback == null) return
        dialog.value = HideDialog(video)
    }

    fun close(): Boolean = (dialog.value != null).also { dialog.value = null }

    /** "Don't recommend channel" pressed: ask to confirm. "Go back" undoes the question. */
    fun askChannel(on: Boolean) {
        val d = dialog.value ?: return
        if (d.pending != null) return
        dialog.value = d.copy(confirmingChannel = on, notice = null)
    }

    fun send(kind: HideKind) {
        val d = dialog.value ?: return
        if (d.pending != null) return
        val video = d.video
        val feedback = video.feedback ?: return
        dialog.value = d.copy(pending = kind, notice = null)
        scope.launch {
            try {
                val tokens = actions().feedbackTokens(feedback)
                val token = when (kind) {
                    HideKind.NOT_INTERESTED -> tokens.notInterested
                    HideKind.CHANNEL -> tokens.dontRecommendChannel
                }
                if (token == null) {
                    log("${video.id}: $kind not offered for this video")
                    update(video.id) { it.copy(pending = null, notice = "YouTube doesn't offer that for this video.") }
                    return@launch
                }
                actions().sendFeedback(token)
                log("${video.id}: $kind sent (${video.channel ?: "?"})")
                if (dialog.value?.video?.id == video.id) dialog.value = null
                onDone(video, kind)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("${video.id}: $kind failed: ${e.javaClass.simpleName}: ${e.message}")
                update(video.id) { it.copy(pending = null, notice = "Couldn't tell YouTube. Nothing changed.") }
                onError(e)
            }
        }
    }

    /** Changes the dialog only while it is still open on [videoId]. */
    private fun update(videoId: String, change: (HideDialog) -> HideDialog) {
        dialog.value?.takeIf { it.video.id == videoId }?.let { dialog.value = change(it) }
    }
}
