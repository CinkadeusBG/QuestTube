package com.questtube.youtube.feeds

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.innertube.InnerTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The signed-in account's feeds and playlists (BRW-1, BRW-4). Channel and search join in P1-5.
 * Every call is one request. Nothing is fetched ahead of the caller asking for it (architecture §4.7).
 */
interface YouTubeFeeds {
    /** First page of [feed], or the page after [continuation]. */
    suspend fun feed(feed: Feed, continuation: String? = null): FeedPage

    /** The videos of one playlist, in order. [playlistId] as in [PlaylistItem.id]. */
    suspend fun playlist(playlistId: String, continuation: String? = null): FeedPage
}

/** [YouTubeFeeds] on the signed-in TV profile. First pages are cached in memory for [cacheMs]. */
class TvYouTubeFeeds(
    private val innerTube: InnerTube,
    private val cacheMs: Long = 3 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) : YouTubeFeeds {
    private val cache = HashMap<String, Pair<Long, FeedPage>>()

    override suspend fun feed(feed: Feed, continuation: String?): FeedPage = browse(feed.browseId, continuation)

    override suspend fun playlist(playlistId: String, continuation: String?): FeedPage =
        browse("VL" + playlistId.removePrefix("VL"), continuation)

    /** Raw response for the bench's `--capture`. Not cached. */
    fun browseRaw(browseId: String?, continuation: String?): String =
        innerTube.call(ClientProfiles.TV, "browse", body(browseId, continuation)).raw

    private suspend fun browse(browseId: String, continuation: String?): FeedPage = withContext(Dispatchers.IO) {
        if (continuation == null) {
            synchronized(cache) { cache[browseId]?.takeIf { clock() - it.first < cacheMs }?.second }?.let { return@withContext it }
        }
        val page = TvFeedParser.parse(innerTube.call(ClientProfiles.TV, "browse", body(browseId, continuation)).json)
        if (continuation == null) synchronized(cache) { cache[browseId] = clock() to page }
        page
    }

    /** Clears the cache, for a refresh button. */
    fun invalidate() = synchronized(cache) { cache.clear() }

    private fun body(browseId: String?, continuation: String?) = buildJsonObject {
        if (continuation != null) put("continuation", continuation) else put("browseId", browseId)
    }
}
