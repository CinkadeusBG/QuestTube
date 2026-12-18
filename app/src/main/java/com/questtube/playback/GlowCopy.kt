package com.questtube.playback

import android.content.Context
import android.media.MediaCodecList
import android.net.Uri
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.questtube.QuestLog
import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.streams.DashManifest
import com.questtube.youtube.streams.FormatSelector
import com.questtube.youtube.streams.ResolvedStreams

/**
 * Glow source G1 (03-architecture.md section 9): a tiny second copy of the video, the lowest stream, decoded
 * in software so it never takes the hardware decoder from the main picture. Video only, no audio is
 * fetched. It draws into a small readable panel that the projection light samples, and [follow] keeps it
 * within [MAX_DRIFT_MS] of the main player. Logs under `QuestTube/Glow`. Call from the main thread.
 */
@OptIn(UnstableApi::class)
class GlowCopy(
    context: Context,
    /**
     * P6-2 found no software AVC, VP9 or AV1 decoder on Horizon OS (only VP8 and MPEG-4). With this set, the
     * copy uses the hardware decoder instead, to measure what a second hardware session costs the picture.
     */
    private val hardware: Boolean = false,
) {
    private val tag = QuestLog.tag("Glow")
    private val player: ExoPlayer = ExoPlayer.Builder(
        context,
        DefaultRenderersFactory(context).setMediaCodecSelector(if (hardware) MediaCodecSelector.DEFAULT else SOFTWARE_ONLY),
    ).setTrackSelector(
        DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true))
        },
    ).build().apply { volume = 0f }

    private var videoId: String? = null
    var corrections = 0
        private set
    var chosen: String = "-"
        private set

    fun setSurface(surface: Surface) {
        player.setVideoSurface(surface)
        Log.i(tag, "copy surface attached")
    }

    /** Starts the copy of [streams] at [startMs]. False when no stream has a software decoder. */
    fun start(streams: ResolvedStreams, startMs: Long): Boolean {
        stop()
        if (streams.isLive) { Log.i(tag, "live: no copy"); return false }
        val decodable: (String, Int, Int, Double) -> Boolean = if (hardware) CodecProbe::accepts else ::softwareAccepts
        val selection = FormatSelector.select(streams, COPY_MAX_HEIGHT, decodable)
            ?: FormatSelector.select(streams, null, decodable)?.takeIf { (it.video.height ?: 0) <= FALLBACK_MAX_HEIGHT }
        if (selection == null) { Log.i(tag, "${streams.videoId}: no stream with a ${if (hardware) "hardware" else "software"} decoder"); return false }
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(if (streams.resolver == "android_vr") ClientProfiles.ANDROID_VR.userAgent else ClientProfiles.WEB.userAgent)
            .setAllowCrossProtocolRedirects(false)
        val mpd = DashManifest.build(selection, streams.durationSeconds ?: 0)
        val manifest = DashManifestParser().parse(Uri.parse("https://www.youtube.com/"), mpd.byteInputStream())
        player.setMediaSource(
            DashMediaSource.Factory(http).createMediaSource(manifest, MediaItem.Builder().setMediaId(streams.videoId).build()),
            startMs,
        )
        player.prepare()
        player.playWhenReady = true
        videoId = streams.videoId
        corrections = 0
        chosen = "${selection.video.codec} ${selection.video.width}x${selection.video.height}@${selection.video.fps}"
        Log.i(tag, "${streams.videoId}: copy ${chosen}")
        return true
    }

    /** Matches the main player's state, and seeks when the copy has drifted more than [MAX_DRIFT_MS]. */
    fun follow(mainPositionMs: Long, mainPlaying: Boolean, speed: Float) {
        if (videoId == null) return
        if (player.playWhenReady != mainPlaying) player.playWhenReady = mainPlaying
        if (player.playbackParameters.speed != speed) player.setPlaybackSpeed(speed)
        if (player.playbackState != ExoPlayer.STATE_READY) return
        if (kotlin.math.abs(player.currentPosition - mainPositionMs) > MAX_DRIFT_MS) {
            // Aim a little ahead: the seek itself takes time to land.
            player.seekTo(mainPositionMs + SEEK_LEAD_MS)
            corrections++
        }
    }

    fun describe(mainPositionMs: Long): String {
        val c = player.videoDecoderCounters?.also { it.ensureUpdated() }
        return "copy ${videoId ?: "none"}: $chosen, decoder ${decoder ?: "-"}, rendered ${c?.renderedOutputBufferCount ?: 0}, " +
            "dropped ${c?.droppedBufferCount ?: 0}, drift ${player.currentPosition - mainPositionMs} ms, corrections $corrections"
    }

    private var decoder: String? = null

    init {
        player.addAnalyticsListener(object : androidx.media3.exoplayer.analytics.AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                decoder = decoderName
                Log.i(tag, "copy decoder $decoderName")
            }

            override fun onPlayerError(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                error: androidx.media3.common.PlaybackException,
            ) {
                // The copy is decoration: on any error it stops and never asks YouTube again by itself.
                Log.w(tag, "copy stopped: ${error.errorCodeName}")
                videoId = null
            }
        })
    }

    fun stop() {
        if (videoId != null) Log.i(tag, describe(0).substringBefore(", drift") + ", stopped")
        videoId = null
        player.stop()
    }

    fun release() = player.release()

    companion object {
        const val COPY_MAX_HEIGHT = 144
        /** When a video has nothing at 144p, the copy may go up to this. */
        const val FALLBACK_MAX_HEIGHT = 360
        const val MAX_DRIFT_MS = 150L
        const val SEEK_LEAD_MS = 50L

        private val softwareDecoders by lazy {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder && !it.isHardwareAccelerated }
        }

        /** Whether a software decoder takes this format, as [CodecProbe.accepts] asks of the hardware. */
        fun softwareAccepts(codec: String, width: Int, height: Int, fps: Double): Boolean {
            val mime = CodecProbe.MIME[codec] ?: return false
            return softwareDecoders.any { info ->
                info.supportedTypes.any { it.equals(mime, ignoreCase = true) } &&
                    info.getCapabilitiesForType(mime).videoCapabilities?.areSizeAndRateSupported(width, height, fps) == true
            }
        }

        private val SOFTWARE_ONLY = MediaCodecSelector { mimeType, requiresSecure, requiresTunneling ->
            MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecure, requiresTunneling).filter { !it.hardwareAccelerated }
        }
    }
}
