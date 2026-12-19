package com.questtube.youtube.history

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.streams.VideoProjection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonObject

/**
 * The signed-in TV `player` call, read-only: one request per video. It is fetched once before playback for
 * the video's [Info.projection] (P8-1), and the same answer gives history reporting its tracking URLs, so
 * reporting asks for nothing more. Its stream URLs are not used (SABR-only on TV, P1-6).
 */
class TvPlayer(private val innerTube: InnerTube, private val script: TvPlayerScript) {
    data class Info(val videoId: String, val projection: VideoProjection, val tracking: TrackingUrls?)

    suspend fun fetch(videoId: String): Info = withContext(Dispatchers.IO) {
        val sts = script.info().signatureTimestamp
        val player = innerTube.call(ClientProfiles.TV, "player", TvHistoryReporter.playerBody(videoId, sts)).json
        Info(videoId, VideoProjection.fromPlayer(player.jsonObject), TrackingUrls.from(player))
    }
}
