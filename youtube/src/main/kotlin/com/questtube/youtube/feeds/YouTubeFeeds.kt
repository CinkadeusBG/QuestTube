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

    /**
     * Search results, or the page after [continuation]. Shorts are left out. [filters] orders and narrows the
     * results (issue #36); pass the same ones with a continuation, since [SearchFormat.FLAT] is applied to
     * each page here and not by YouTube.
     */
    suspend fun search(query: String, continuation: String? = null, filters: SearchFilters = SearchFilters.NONE): FeedPage

    /** Completions for a partly typed query. Not personalised: the suggest service is called signed out. */
    suspend fun suggestions(query: String): List<String>

    /**
     * The account's Shorts, endless (issue #25). The first page is two requests in a row: the start, then the
     * first batch of the sequence. Each later page, from [continuation], is one. Never cached: each start is a
     * fresh run.
     */
    suspend fun shorts(continuation: String? = null): FeedPage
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

    override suspend fun search(query: String, continuation: String?, filters: SearchFilters): FeedPage = withContext(Dispatchers.IO) {
        val page = TvSearchParser.parse(innerTube.call(ClientProfiles.TV, "search", buildJsonObject {
            if (continuation != null) put("continuation", continuation) else {
                put("query", query)
                filters.params?.let { put("params", it) }
            }
        }).json)
        page.copy(items = page.items.filter(filters::keeps))
    }

    /** One search with hand-made `params`, for the bench to try what YouTube honours. Not for the app. */
    fun searchWithParams(query: String, params: String): FeedPage = TvSearchParser.parse(
        innerTube.call(ClientProfiles.TV, "search", buildJsonObject { put("query", query); put("params", params) }).json,
    )

    override suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val q = java.net.URLEncoder.encode(query, Charsets.UTF_8)
        val url = "$SUGGEST_URL?client=youtube&gs_ri=youtube&ds=yt&hl=${ClientProfiles.LANGUAGE}&gl=${ClientProfiles.REGION}&q=$q"
        SuggestionsParser.parse(innerTube.getText(ClientProfiles.WEB, url))
    }

    override suspend fun shorts(continuation: String?): FeedPage = withContext(Dispatchers.IO) {
        if (continuation != null) return@withContext sequence(continuation)
        // The seedless start, as SmartTube sends it: no Short of ours to begin from.
        val start = ShortsParser.start(innerTube.call(ClientProfiles.TV, "reel/reel_item_watch", buildJsonObject {
            put("disablePlayerResponse", true)
            put("inputType", "REEL_WATCH_INPUT_TYPE_SEEDLESS")
            put("params", SHORTS_SEEDLESS_PARAMS)
        }).json)
        val rest = start.sequence?.let { sequence(it) }
        val first = listOfNotNull(start.first)
        FeedPage(first + rest?.items.orEmpty().filter { it.id != start.first?.id }, rest?.continuation, "Shorts")
    }

    private fun sequence(token: String): FeedPage = ShortsParser.sequence(
        innerTube.call(ClientProfiles.TV, "reel/reel_watch_sequence", buildJsonObject { put("sequenceParams", token) }).json,
    )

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

        /** SmartTube `BrowseApiHelper.REEL` (`"params":"CA8%3D"`), URL-encoded as it sends it. Checked 19 Dec 2026. */
        const val SHORTS_SEEDLESS_PARAMS = "CA8%3D"
    }
}
