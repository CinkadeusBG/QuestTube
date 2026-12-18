package com.questtube.playback

import android.util.Log
import com.questtube.QuestLog
import com.questtube.youtube.streams.FormatSelector
import com.questtube.youtube.streams.ResolvedStreams
import com.questtube.youtube.streams.Selection
import com.questtube.youtube.streams.StreamException
import com.questtube.youtube.streams.StreamResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Resolver → format selection → player (architecture section 5). */
class YouTubePlayback(
    private val controller: PlaybackController,
    private val resolver: StreamResolver,
) {
    private val tag = QuestLog.tag("Playback")

    data class Started(val streams: ResolvedStreams, val selection: Selection?)

    /**
     * Resolves and starts [videoId] at [startMs]. [maxHeight] is the quality menu's cap, null for the highest.
     */
    suspend fun play(
        videoId: String,
        maxHeight: Int?,
        label: String,
        startMs: Long = 0,
        /** Told why, in words for the screen, when nothing playable comes back (P5-9). */
        onCannotPlay: (String) -> Unit = {},
    ): Started? {
        val streams = try {
            withContext(Dispatchers.IO) { resolver.resolve(videoId) }
        } catch (e: StreamException) {
            Log.w(tag, "$label: can't play this video here (${e.failure})")
            onCannotPlay(Failures.reason(e.failure, e.message))
            return null
        }
        return start(streams, maxHeight, label, startMs) ?: null.also { onCannotPlay(Failures.NO_FORMAT) }
    }

    /**
     * Plays already-resolved [streams] again with another quality cap, from [startMs] (P5-5). No request
     * to YouTube: the URLs from the lookup are reused.
     */
    fun start(streams: ResolvedStreams, maxHeight: Int?, label: String, startMs: Long): Started? {
        val selection = if (streams.isLive) null else FormatSelector.select(streams, maxHeight, CodecProbe::accepts)
        if (!streams.isLive && selection == null) {
            Log.w(tag, "$label: no decodable format")
            return null
        }
        val chosen = selection?.let {
            "${it.video.codec} ${it.video.width}x${it.video.height}@${it.video.fps} + ${it.audio.codec} ${(it.audio.bitrate ?: 0) / 1000} kbit/s"
        } ?: "live HLS"
        // Which YouTube client signed the URL (`c=`), never the URL itself.
        val signer = selection?.video?.url?.let { android.net.Uri.parse(it).getQueryParameter("c") } ?: "-"
        Log.i(tag, "$label: ${streams.resolver}, chose $chosen, url client $signer")
        controller.play(streams, selection, label, startMs)
        return Started(streams, selection)
    }
}

/**
 * P2-3's check, run on the headset by the debug command `run-tests`: each run plays for 60 s once
 * playback has started, then logs the session line and a verdict. Decoded size must equal the chosen
 * format and dropped frames stay under 1%. One resolve per run, one run at a time.
 */
class PlaybackTestRunner(
    private val controller: PlaybackController,
    private val playback: YouTubePlayback,
    /** Results are also written here: the headset's log buffer turns over in minutes. */
    private val results: java.io.File,
) {
    private val tag = QuestLog.tag("PlaybackTest")

    private fun record(line: String) {
        Log.i(tag, line)
        results.appendText("${java.time.LocalTime.now().withNano(0)} $line\n")
    }

    suspend fun run(runs: List<Triple<String, String, Int?>>) {
        results.writeText("")
        var passed = 0
        for ((id, name, maxHeight) in runs) {
            val label = "$name ${maxHeight?.let { "${it}p" } ?: "auto"}"
            val started = playback.play(id, maxHeight, label)
            started?.let { s ->
                record("start $label: ${s.streams.resolver}, " + (s.selection?.let { "${it.video.codec} ${it.video.width}x${it.video.height}@${it.video.fps}" } ?: "live HLS"))
            }
            if (started == null) {
                record("FAIL $label: did not start")
                delay(2000)
                continue
            }
            val ready = withTimeoutOrNull(30_000) {
                while (!controller.isReady && !controller.hasError) delay(250)
                controller.isReady
            } == true
            if (!ready) {
                record("FAIL $label: not ready after 30 s${if (controller.hasError) " (player error)" else ""}")
                controller.stop()
                delay(2000)
                continue
            }
            delay(60_000)
            val size = controller.decodedSize
            val chosen = started.selection?.video
            val sizeOk = size.width > 0 && (chosen == null || (size.width == chosen.width && size.height == chosen.height))
            val dropped = controller.droppedPercent()
            val ok = sizeOk && dropped < 1.0 && !controller.hasError
            if (ok) passed++
            record(
                "${if (ok) "PASS" else "FAIL"} $label: ${controller.sessionLine()}" +
                    (chosen?.let { ", chosen ${it.width}x${it.height}" } ?: "") +
                    if (!sizeOk) " SIZE MISMATCH" else "",
            )
            controller.stop()
            delay(2000)
        }
        record("done: $passed of ${runs.size} pass")
    }
}
