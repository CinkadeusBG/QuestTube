package com.questtube.youtube.history

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.innertube.InnerTubeException

/**
 * The signature timestamp the signed-in TV `player` call needs. Without it the answer is "The page needs
 * to be reloaded". Follows yt-dlp `_video.py` (read 17 Dec 2026): the player ID comes from `iframe_api`,
 * and the 8-digit timestamp from the `tv-player-ias-tcl` variant of that player. Two GETs, kept for
 * [maxAgeMs] because the player changes only every few days.
 */
class TvPlayerScript(
    private val innerTube: InnerTube,
    private val maxAgeMs: Long = 6 * 60 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var cached: Pair<Long, Info>? = null

    data class Info(val playerId: String, val signatureTimestamp: Int)

    @Synchronized
    fun info(): Info {
        cached?.let { (at, info) -> if (clock() - at < maxAgeMs) return info }
        val iframe = innerTube.getText(ClientProfiles.TV, IFRAME_API)
        val playerId = PLAYER_ID.find(iframe)?.groupValues?.get(1)
            ?: throw InnerTubeException("iframe_api", null, "no player ID in iframe_api")
        val js = innerTube.getText(ClientProfiles.TV, scriptUrl(playerId))
        val sts = STS.find(js)?.groupValues?.get(1)?.toIntOrNull()
            ?: throw InnerTubeException("tv-player-ias-tcl", null, "no signature timestamp in the TV player script")
        return Info(playerId, sts).also { cached = clock() to it }
    }

    companion object {
        const val IFRAME_API = "https://www.youtube.com/iframe_api"
        fun scriptUrl(playerId: String) =
            "https://www.youtube.com/s/player/$playerId/tv-player-ias-tcl.vflset/tv-player-ias-tcl.js"
        val PLAYER_ID = Regex("""player\\?/([0-9a-fA-F]{8})\\?/""")
        val STS = Regex("""(?:signatureTimestamp|sts)\s*:\s*([0-9]{5,8})""")
    }
}
