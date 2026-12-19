package com.questtube.playback

import android.content.Context
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import java.io.File
import java.io.IOException
import android.media.MediaCodecList
import android.net.Uri
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import com.questtube.QuestLog
import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.streams.DashManifest
import com.questtube.youtube.streams.ResolvedStreams
import com.questtube.youtube.streams.Selection

/**
 * One ExoPlayer, drawing straight onto the video panel's surface. The picture never passes through
 * Android's view system.
 *
 * Logs under `QuestTube/Playback`: the video decoder when it starts, and one line per session with the
 * decoder, video size, frames rendered and dropped, and stalls. Media URLs are never logged; the caller
 * gives a label instead. Call from the main thread.
 */
@OptIn(UnstableApi::class)
class PlaybackController(context: Context) {
    private val tag = QuestLog.tag("Playback")
    // Seek steps are 10 s both ways. ExoPlayer reports a pending seek's target as the position, so
    // quick steps add up: three flicks move 30 s.
    private val player: ExoPlayer = ExoPlayer.Builder(context)
        .setSeekBackIncrementMs(SEEK_STEP_MS)
        .setSeekForwardIncrementMs(SEEK_STEP_MS)
        .build()
    private var label: String? = null
    private var decoderName: String? = null
    private var videoSize: VideoSize = VideoSize.UNKNOWN
    private var wasReady = false
    private var sessionLogged = false

    /**
     * True once the current video's first frame is on the surface. Until then the surface still holds the
     * previous video's last frame, so the screen shows a loading page in its place (P4 owner report).
     */
    @Volatile var firstFrameShown = false
        private set
    private var startedAt = 0L

    /** Paused by you, readable from any thread (the layout system's). Mirrors `playWhenReady`. */
    @Volatile var paused = false
        private set
    private val trace = MediaTrace(context.getExternalFilesDir(null)?.let { File(it, "media-trace.txt") })

    /** Times the player ran out of data after it had started. */
    var stalls = 0
        private set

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

            override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
                if (!firstFrameShown) Log.i(tag, "first frame ${android.os.SystemClock.elapsedRealtime() - startedAt} ms after start: ${label ?: "-"}")
                firstFrameShown = true
            }

            override fun onVideoSizeChanged(eventTime: AnalyticsListener.EventTime, videoSize: VideoSize) {
                this@PlaybackController.videoSize = videoSize
                if (videoSize.width > 0 && videoSize.height > 0) onVideoSize?.invoke(videoSize)
            }

            override fun onLoadStarted(eventTime: AnalyticsListener.EventTime, info: LoadEventInfo, data: MediaLoadData, retryCount: Int) =
                trace.add("start  " + describe(info, data) + if (retryCount > 0) " retry $retryCount" else "")

            override fun onLoadCompleted(eventTime: AnalyticsListener.EventTime, info: LoadEventInfo, data: MediaLoadData) =
                trace.add("done   " + describe(info, data) + " got ${info.bytesLoaded} in ${info.loadDurationMs} ms")

            override fun onLoadCanceled(eventTime: AnalyticsListener.EventTime, info: LoadEventInfo, data: MediaLoadData) =
                trace.add("cancel " + describe(info, data) + " got ${info.bytesLoaded} in ${info.loadDurationMs} ms")

            override fun onLoadError(eventTime: AnalyticsListener.EventTime, info: LoadEventInfo, data: MediaLoadData, error: IOException, wasCanceled: Boolean) =
                trace.add("ERROR  " + describe(info, data) + " ${error.javaClass.simpleName}")

            override fun onPlayerError(eventTime: AnalyticsListener.EventTime, error: androidx.media3.common.PlaybackException) {
                val http = generateSequence(error as Throwable) { it.cause }
                    .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>().firstOrNull()
                val detail = http?.let {
                    val track = (it.dataSpec.uri.getQueryParameter("itag") ?: "?") + " (url client " + (it.dataSpec.uri.getQueryParameter("c") ?: "-") + ")"
                    "HTTP ${it.responseCode} on itag $track at byte ${it.dataSpec.position} (+${it.dataSpec.length}), " +
                        "media time ${player.currentPosition / 1000} s"
                } ?: error.cause?.javaClass?.simpleName
                Log.w(tag, "player error ${error.errorCodeName}: $detail")
                // YouTube sometimes says why in the body. Collapsed to one line and cut short.
                http?.responseBody?.takeIf { it.isNotEmpty() }?.let { body ->
                    Log.w(tag, "refusal body: " + String(body.copyOf(minOf(body.size, 400))).replace(Regex("\\s+"), " "))
                }
                trace.add("PLAYER ERROR $detail")
                val network = error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                val itag = http?.dataSpec?.uri?.getQueryParameter("itag")?.toIntOrNull()
                onError?.invoke(Failure(http?.responseCode, network, error.errorCodeName, player.currentPosition, itag))
                trace.write("session $label, error at ${player.currentPosition} ms")
                logSessionLine("error ${error.errorCodeName}")
            }
        })
        player.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                paused = !playWhenReady
            }

            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_READY -> wasReady = true
                    Player.STATE_BUFFERING -> if (wasReady) stalls++
                    Player.STATE_ENDED -> { logSessionLine("ended"); onEnded?.invoke() }
                }
            }
        })
    }

    val isPlaying: Boolean get() = player.isPlaying
    val isReady: Boolean get() = player.playbackState == Player.STATE_READY
    val decodedSize: VideoSize get() = videoSize
    /** The playing video's frame rate as the decoder was given it, or null while unknown (P7-1). */
    val frameRate: Float? get() = player.videoFormat?.frameRate?.takeIf { it > 0f }
    val hasError: Boolean get() = player.playerError != null

    /**
     * Why the player stopped: an HTTP status ([httpCode], e.g. R29's 403), a lost connection ([network]), or
     * something else such as the decoder ([codeName]). [positionMs] is where it stopped.
     */
    data class Failure(val httpCode: Int?, val network: Boolean, val codeName: String, val positionMs: Long, val itag: Int? = null)

    /** Told on the main thread when the player stops on an error (R29, P5-9). */
    var onError: ((Failure) -> Unit)? = null

    /** After an error: prepares the same media again, from where it stopped (a dropped connection, P5-9). */
    fun retry() {
        Log.i(tag, "retrying at ${player.currentPosition / 1000} s")
        firstFrameShown = false
        player.prepare()
    }

    /** Told on the main thread when a video plays to its end (P5-4: autoplay). */
    var onEnded: (() -> Unit)? = null

    /** Told each real video size, on the main thread, so the screen can take the video's shape. */
    var onVideoSize: ((VideoSize) -> Unit)? = null

    /**
     * Told on the main thread, before the decoder starts, the size of the stream chosen to play. The screen
     * takes the video's shape then, while nothing is drawing to its surface: rebuilding the curved video
     * panel under a running decoder abandons the surface's buffers and fails the playback (18 Dec 2026).
     */
    var onChosenSize: ((width: Int, height: Int) -> Unit)? = null

    /** Called by the video panel when its surface exists. */
    fun setSurface(surface: Surface) {
        player.setVideoSurface(surface)
        Log.i(tag, "video surface attached")
    }

    /** Lets go of the video surface, so its panel can be destroyed. The next panel's surface is set by [setSurface]. */
    fun detachSurface() {
        player.clearVideoSurface()
        Log.i(tag, "video surface detached")
    }

    /** A plain URL, such as a public test stream. */
    fun play(uri: String, label: String) = start(label) { player.setMediaItem(MediaItem.fromUri(uri)) }

    /**
     * A resolved YouTube video. On demand: the chosen video and audio streams joined by a generated DASH
     * manifest. Live: YouTube's own HLS manifest.
     */
    /** The current session's rewritten stream requests (R29), counted for the session line. */
    private var streamRequests: StreamRequests? = null

    fun play(streams: ResolvedStreams, selection: Selection?, label: String, startMs: Long = 0) {
        // The agent is a default header, so StreamRequests can set the visionOS one per request (R29).
        val plain = DefaultHttpDataSource.Factory()
            .setUserAgent(null)
            .setDefaultRequestProperties(mapOf("User-Agent" to userAgentFor(streams.resolver)))
            .setKeepPostFor302Redirects(true)
            .setAllowCrossProtocolRedirects(false)
        val requests = StreamRequests().also { streamRequests = it }
        // Bounded pieces outside, so each piece is its own request with its own rn (R29).
        val upstream = ChunkedDataSource.Factory(androidx.media3.datasource.ResolvingDataSource.Factory(plain) { requests.transform(it) })
        val http: androidx.media3.datasource.DataSource.Factory =
            if (com.questtube.BuildConfig.DEBUG) androidx.media3.datasource.DataSource.Factory { DroppableDataSource(upstream.createDataSource()) }
            else upstream
        val source: MediaSource = if (streams.isLive) {
            HlsMediaSource.Factory(http).setLoadErrorHandlingPolicy(NoRetryOn4xx).createMediaSource(MediaItem.fromUri(streams.hlsManifestUrl!!))
        } else {
            val mpd = DashManifest.build(selection!!, streams.durationSeconds ?: 0)
            val manifest = DashManifestParser().parse(Uri.parse("https://www.youtube.com/"), mpd.byteInputStream())
            DashMediaSource.Factory(http).setLoadErrorHandlingPolicy(NoRetryOn4xx).createMediaSource(manifest, MediaItem.Builder().setMediaId(streams.videoId).build())
        }
        selection?.video?.let { v -> val w = v.width; val h = v.height; if (w != null && h != null && w > 0 && h > 0) onChosenSize?.invoke(w, h) }
        start(label) { player.setMediaSource(source, startMs) }
    }

    private fun start(label: String, setMedia: () -> Unit) {
        endSession("replaced")
        firstFrameShown = false
        startedAt = android.os.SystemClock.elapsedRealtime()
        this.label = label
        sessionLogged = false
        trace.reset()
        stalls = 0
        wasReady = false
        setMedia()
        player.prepare()
        player.playWhenReady = true
        Log.i(tag, "session start: $label")
    }

    /** Playback speed, 1 = normal. Kept across videos, as the player keeps it. */
    val speed: Float get() = player.playbackParameters.speed

    fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        Log.i(tag, "speed $speed")
    }

    fun pause() { player.playWhenReady = false }

    fun resume() { player.playWhenReady = true }

    fun togglePause() { player.playWhenReady = !player.playWhenReady }

    /** Moves [steps] times 10 s. Each step is its own seek, so steps arriving mid-seek accumulate. */
    fun seekSteps(steps: Int) {
        repeat(kotlin.math.abs(steps)) { if (steps > 0) player.seekForward() else player.seekBack() }
    }

    /** Jumps to [ms], clamped to the video. Used by the seek bar and previous. */
    fun seekTo(ms: Long) {
        val d = durationMs
        player.seekTo(if (d > 0) ms.coerceIn(0, d) else ms.coerceAtLeast(0))
    }

    /** True for a live stream. Its position and duration are within the DVR window. */
    val isLive: Boolean get() = player.isCurrentMediaItemLive

    /** How far behind the newest point of the live window, in ms. 0 when not live. */
    val behindLiveMs: Long get() = if (isLive && player.duration != androidx.media3.common.C.TIME_UNSET)
        (player.duration - player.currentPosition).coerceAtLeast(0) else 0

    /** Jumps to the live edge (the player's default position for a live stream). */
    fun goLive() {
        player.seekToDefaultPosition()
        Log.i(tag, "jump to live")
    }

    val positionMs: Long get() = player.currentPosition
    /** The video's length, or -1 while unknown (and for live streams without a fixed end). */
    val durationMs: Long get() = player.duration.let { if (it == androidx.media3.common.C.TIME_UNSET) -1 else it }
    /** How far the player has loaded ahead, for the seek bar's buffered shading. */
    val bufferedMs: Long get() = player.bufferedPosition
    /** True when playback is wanted (not paused), even while buffering. */
    val playWhenReady: Boolean get() = player.playWhenReady

    /** The session line, without ending the session. */
    fun sessionLine(): String {
        val counters = player.videoDecoderCounters
        counters?.ensureUpdated()
        val rendered = counters?.renderedOutputBufferCount ?: 0
        val dropped = counters?.droppedBufferCount ?: 0
        val pct = droppedPercent()
        val name = decoderName
        return "session ${label ?: "-"}: decoder ${name ?: "none"} (${name?.let(::hardwareLabel) ?: "-"}), " +
            "video ${videoSize.width}x${videoSize.height}, rendered $rendered, dropped $dropped (${"%.2f".format(pct)}%), " +
            "stalls $stalls, position ${player.currentPosition / 1000} s"
    }

    fun droppedPercent(): Double {
        val c = player.videoDecoderCounters ?: return 0.0
        c.ensureUpdated()
        val total = c.renderedOutputBufferCount + c.droppedBufferCount
        return if (total > 0) 100.0 * c.droppedBufferCount / total else 0.0
    }

    fun stop() {
        firstFrameShown = false
        endSession("stopped")
        player.stop()
    }

    fun release() {
        endSession("released")
        player.release()
    }

    /**
     * The one line per session (AGENTS.md). Logged when the video ends or fails, or when the session is
     * replaced, stopped or released, whichever comes first. Ending or failing keeps the counters
     * readable until the session is cleared.
     */
    private fun logSessionLine(reason: String) {
        if (label == null || sessionLogged) return
        sessionLogged = true
        if (!reason.startsWith("error")) trace.write("session $label, ended: $reason")
        Log.i(tag, sessionLine() + ", ${streamRequests?.count ?: 0} stream requests, ended: $reason")
    }

    private fun endSession(reason: String) {
        if (label == null) return
        logSessionLine(reason)
        label = null
        // decoderName is kept: when the next video needs the same kind, ExoPlayer reuses the decoder without
        // announcing it again, and the session line showed "none" (P7-1, 18 Dec 2026).
        videoSize = VideoSize.UNKNOWN
    }

    private fun describe(info: LoadEventInfo, data: MediaLoadData): String {
        val itag = info.dataSpec.uri.getQueryParameter("itag") ?: info.dataSpec.uri.lastPathSegment ?: "?"
        val type = when (data.trackType) { androidx.media3.common.C.TRACK_TYPE_VIDEO -> "v"; androidx.media3.common.C.TRACK_TYPE_AUDIO -> "a"; else -> "-" }
        val media = if (data.mediaStartTimeMs == androidx.media3.common.C.TIME_UNSET) "" else " media ${data.mediaStartTimeMs / 1000.0}s"
        return "$type itag $itag bytes ${info.dataSpec.position}+${info.dataSpec.length}$media"
    }

    private fun userAgentFor(resolver: String) =
        if (resolver == "android_vr") ClientProfiles.ANDROID_VR.userAgent else ClientProfiles.WEB.userAgent

    private fun hardwareLabel(decoderName: String): String {
        val info = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.firstOrNull { it.name == decoderName }
            ?: return "unknown"
        return if (info.isHardwareAccelerated) "hardware" else "software"
    }

    /**
     * AGENTS.md: never retry a 4xx. Media3's default policy retries any HTTP error a few times (R29's trace
     * showed a 403 asked for five times). A 4xx now fails the load at once; other errors keep the default.
     */
    private object NoRetryOn4xx : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val code = (info.exception as? HttpDataSource.InvalidResponseCodeException)?.responseCode
            return if (code != null && code in 400..499) C.TIME_UNSET else super.getRetryDelayMsFor(info)
        }
    }

    companion object {
        const val SEEK_STEP_MS = 10_000L
    }
}
