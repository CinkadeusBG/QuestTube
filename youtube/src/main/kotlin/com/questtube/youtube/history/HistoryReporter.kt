package com.questtube.youtube.history

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.actions.WriteGuard
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.innertube.JsonTree
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlin.random.Random

/** Puts played videos in the account's watch history (architecture 4.6). */
interface HistoryReporter {
    /** Called when playback starts. Returns null when YouTube gave no tracking URLs for the video. */
    suspend fun start(videoId: String): PlaybackReport?

    /** As [start], from a `player` answer already fetched for this playback (P8-1): no second `player` call. */
    suspend fun start(info: TvPlayer.Info): PlaybackReport? = start(info.videoId)
}

/** One playback's reports. Positions are seconds into the video. */
interface PlaybackReport {
    /** Reports that the span from [fromSeconds] to [toSeconds] was watched. */
    suspend fun watched(fromSeconds: Double, toSeconds: Double)
}

/**
 * The signed-in TV `player` call gives `playbackTracking` URLs. Calling the playback URL once at start and
 * the watch-time URL as playback goes on is what puts a video in history. Query parameters per yt-dlp
 * `_mark_watched` (read 17 Dec 2026): `ver=2`, a random 16-character `cpn` shared by one playback, `cmt`
 * the current position, and `st`/`et` the watched span. The URLs' own `el` is kept: yt-dlp overrides
 * it only because the web default is Shorts. Each ping is one GET, never retried.
 */
class TvHistoryReporter(
    private val innerTube: InnerTube,
    private val script: TvPlayerScript,
    private val guard: WriteGuard,
    private val random: Random = Random.Default,
) : HistoryReporter {

    override suspend fun start(videoId: String): PlaybackReport? {
        guard.check()
        return start(TvPlayer(innerTube, script).fetch(videoId))
    }

    override suspend fun start(info: TvPlayer.Info): PlaybackReport? = withContext(Dispatchers.IO) {
        guard.check()
        val urls = info.tracking ?: return@withContext null
        val cpn = cpn(random)
        innerTube.ping(ClientProfiles.TV, TrackingUrls.playback(urls.playback, cpn, 0.0))
        object : PlaybackReport {
            override suspend fun watched(fromSeconds: Double, toSeconds: Double) {
                guard.check()
                withContext(Dispatchers.IO) {
                    innerTube.ping(ClientProfiles.TV, TrackingUrls.watchtime(urls.watchtime, cpn, fromSeconds, toSeconds))
                }
            }
        }
    }

    companion object {
        private const val CPN_ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"

        fun cpn(random: Random) = String(CharArray(16) { CPN_ALPHABET[random.nextInt(256) and 63] })

        fun playerBody(videoId: String, sts: Int): JsonObject = buildJsonObject {
            put("videoId", videoId)
            putJsonObject("playbackContext") {
                putJsonObject("contentPlaybackContext") {
                    put("html5Preference", "HTML5_PREF_WANTS")
                    put("signatureTimestamp", sts)
                }
            }
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
    }
}

data class TrackingUrls(val playback: String, val watchtime: String) {
    companion object {
        fun from(player: JsonElement): TrackingUrls? {
            val t = player.jsonObject["playbackTracking"] as? JsonObject ?: return null
            val playback = (t["videostatsPlaybackUrl"] as? JsonObject)?.get("baseUrl").let(JsonTree::text) ?: return null
            val watchtime = (t["videostatsWatchtimeUrl"] as? JsonObject)?.get("baseUrl").let(JsonTree::text) ?: return null
            return TrackingUrls(playback, watchtime)
        }

        fun playback(base: String, cpn: String, position: Double): String =
            base.toHttpUrl().newBuilder().set("ver", "2").set("cpn", cpn).set("cmt", fmt(position)).build().toString()

        fun watchtime(base: String, cpn: String, from: Double, to: Double): String =
            base.toHttpUrl().newBuilder().set("ver", "2").set("cpn", cpn).set("cmt", fmt(to))
                .set("st", fmt(from)).set("et", fmt(to)).build().toString()

        private fun HttpUrl.Builder.set(name: String, value: String) = setQueryParameter(name, value)
        private fun fmt(seconds: Double) = "%.3f".format(java.util.Locale.ROOT, seconds)
    }
}
