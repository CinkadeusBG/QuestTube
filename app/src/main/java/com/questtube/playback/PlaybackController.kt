package com.questtube.playback

import android.content.Context
import android.media.MediaCodecList
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.questtube.QuestLog

/**
 * One ExoPlayer, drawing straight onto the video panel's surface. The picture never passes through
 * Android's view system.
 *
 * Logs under `QuestTube/Playback`: the video decoder when it starts, and one line per session with the
 * decoder, video size, and frames rendered and dropped. Media URLs are never logged; the caller gives a
 * label instead.
 */
@OptIn(UnstableApi::class)
class PlaybackController(context: Context) {
    private val tag = QuestLog.tag("Playback")
    private val player: ExoPlayer = ExoPlayer.Builder(context).build()
    private var label: String? = null
    private var decoderName: String? = null
    private var videoSize: VideoSize = VideoSize.UNKNOWN

    init {
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                this@PlaybackController.decoderName = decoderName
                Log.i(tag, "video decoder $decoderName (${hardwareLabel(decoderName)}), started in ${initializationDurationMs} ms")
            }

            override fun onVideoSizeChanged(eventTime: AnalyticsListener.EventTime, videoSize: VideoSize) {
                this@PlaybackController.videoSize = videoSize
            }
        })
    }

    /** Called by the video panel when its surface exists. */
    fun setSurface(surface: Surface) {
        player.setVideoSurface(surface)
        Log.i(tag, "video surface attached")
    }

    fun play(uri: String, label: String) {
        endSession("replaced")
        this.label = label
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = true
        Log.i(tag, "session start: $label")
    }

    fun pause() { player.playWhenReady = false }

    fun resume() { player.playWhenReady = true }

    /** The session line, without ending the session. Used by the debug `stats` command. */
    fun sessionLine(): String {
        val counters = player.videoDecoderCounters
        counters?.ensureUpdated()
        val rendered = counters?.renderedOutputBufferCount ?: 0
        val dropped = counters?.droppedBufferCount ?: 0
        val pct = if (rendered + dropped > 0) 100.0 * dropped / (rendered + dropped) else 0.0
        val name = decoderName
        return "session ${label ?: "-"}: decoder ${name ?: "none"} (${name?.let(::hardwareLabel) ?: "-"}), " +
            "video ${videoSize.width}x${videoSize.height}, rendered $rendered, dropped $dropped (${"%.2f".format(pct)}%), " +
            "position ${player.currentPosition / 1000} s"
    }

    fun release() {
        endSession("released")
        player.release()
    }

    private fun endSession(reason: String) {
        if (label == null) return
        Log.i(tag, sessionLine() + ", ended: $reason")
        label = null
        decoderName = null
        videoSize = VideoSize.UNKNOWN
    }

    private fun hardwareLabel(decoderName: String): String {
        val info = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.firstOrNull { it.name == decoderName }
            ?: return "unknown"
        return if (info.isHardwareAccelerated) "hardware" else "software"
    }
}
