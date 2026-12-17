package com.questtube.youtube.feeds

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.innertube.InnerTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The signed-in account's feeds and playlists, channel pages, and search (BRW-1, BRW-3, BRW-4, EXT-1).
 * Every call is one request. Nothing is fetched ahead of the caller asking for it (architecture §4.7).
 */
interface YouTubeFeeds {
    /** First page of [feed], or the page after [continuation]. */
    suspend fun feed(feed: Feed, continuation: String? = null): FeedPage

    /** The videos of one playlist, in order. [playlistId] as in [PlaylistItem.id]. */
    suspend fun playlist(playlistId: String, continuation: String? = null): FeedPage

    /** A channel's header and shelves. [ChannelPage.uploads] holds its recent uploads. */
    suspend fun channel(channelId: String): ChannelPage

    /** The next part of one channel shelf, from [ChannelShelf.continuation]. */
    suspend fun channelShelf(continuation: String): FeedPage

    /** Search results, or the page after [continuation]. Shorts are left out. */
    suspend fun search(query: String, continuation: String? = null): FeedPage

    /** Completions for a partly typed query. Not personalised: the suggest service is called signed out. */
    suspend fun suggestions(query: String): List<String>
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

    override suspend fun channel(channelId: String): ChannelPage = withContext(Dispatchers.IO) {
        TvChannelParser.parse(channelId, innerTube.call(ClientProfiles.TV, "browse", body(channelId, null)).json)
    }

    override suspend fun channelShelf(continuation: String): FeedPage = withContext(Dispatchers.IO) {
        TvFeedParser.parse(innerTube.call(ClientProfiles.TV, "browse", body(null, continuation)).json)
    }

    override suspend fun search(query: String, continuation: String?): FeedPage = withContext(Dispatchers.IO) {
        TvSearchParser.parse(innerTube.call(ClientProfiles.TV, "search", buildJsonObject {
            if (continuation != null) put("continuation", continuation) else put("query", query)
        }).json)
    }

    override suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val q = java.net.URLEncoder.encode(query, Charsets.UTF_8)
        val url = "$SUGGEST_URL?client=youtube&gs_ri=youtube&ds=yt&hl=${ClientProfiles.LANGUAGE}&gl=${ClientProfiles.REGION}&q=$q"
        SuggestionsParser.parse(innerTube.getText(ClientProfiles.WEB, url))
    }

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

    companion object {
        /** YouTube.js `URLS.YT_SUGGESTIONS` + `/complete/search`. */
        const val SUGGEST_URL = "https://suggestqueries-clients6.youtube.com/complete/search"
    }
}
