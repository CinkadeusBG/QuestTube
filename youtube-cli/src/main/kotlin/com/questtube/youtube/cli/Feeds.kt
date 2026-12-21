package com.questtube.youtube.cli

import com.questtube.youtube.feeds.ChannelItem
import com.questtube.youtube.feeds.Feed
import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.FeedPage
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.TvFeedParser
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.feeds.VideoItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/** Bench command name to feed. */
internal val FEED_COMMANDS = mapOf(
    "home" to Feed.HOME,
    "subs" to Feed.SUBSCRIPTIONS,
    "history" to Feed.HISTORY,
    "watchlater" to Feed.WATCH_LATER,
    "liked" to Feed.LIKED,
    "playlists" to Feed.PLAYLISTS,
    "channels" to Feed.CHANNELS,
)

/**
 * `home|subs|history|watchlater|liked|playlists|channels [--pages N] [--capture]` and
 * `playlist ID [--pages N] [--capture]`. Pages are fetched one after another, only as many as asked
 * for (at most 3). With two or more pages it reports whether page two repeats page one.
 */
internal fun feedCommand(cmd: String, args: List<String>): Int {
    val pages = (args.indexOf("--pages").takeIf { it >= 0 }?.let { args.getOrNull(it + 1)?.toIntOrNull() } ?: 1).coerceIn(1, 3)
    val capture = "--capture" in args
    val browseId = if (cmd == "playlist") {
        val id = args.firstOrNull { !it.startsWith("--") && it.toIntOrNull() == null }
            ?: run { System.err.println("playlist needs an ID"); return 2 }
        "VL" + id.removePrefix("VL")
    } else FEED_COMMANDS.getValue(cmd).browseId

    val feeds = TvYouTubeFeeds(innerTube())
    val got = mutableListOf<FeedPage>()
    var continuation: String? = null
    for (n in 1..pages) {
        if (n > 1 && continuation == null) { println("-- no page $n: the feed has no more"); break }
        val raw = feeds.browseRaw(if (n == 1) browseId else null, continuation)
        if (capture) capture("$cmd-${browseId.take(24)}-p$n.json", raw)
        val page = TvFeedParser.parse(Json.parseToJsonElement(raw).jsonObject)
        got += page
        println("-- page $n${page.title?.let { " ($it)" } ?: ""}: ${page.items.size} items, next page ${if (page.continuation != null) "available" else "none"}")
        page.items.forEachIndexed { i, item -> println("%3d %s".format(i + 1, describeItem(item))) }
        continuation = page.continuation
    }
    val total = got.sumOf { it.items.size }
    println("-- total $total items over ${got.size} page(s)")
    if (got.size >= 2) {
        val first = got[0].items.map { it.id }.toSet()
        val repeated = got[1].items.count { it.id in first }
        println("-- page 2 repeats $repeated of its ${got[1].items.size} items from page 1: ${if (repeated < got[1].items.size) "pages differ" else "SAME"}")
    }
    return if (total > 0) 0 else 1
}

/** `shorts [--pages N]`: the Shorts sequence (issue #25), pages one after another, at most 3. Read-only. */
internal fun shortsCommand(args: List<String>): Int {
    val pages = (args.indexOf("--pages").takeIf { it >= 0 }?.let { args.getOrNull(it + 1)?.toIntOrNull() } ?: 1).coerceIn(1, 3)
    val feeds = TvYouTubeFeeds(innerTube())
    val seen = HashSet<String>()
    var continuation: String? = null
    var total = 0
    for (n in 1..pages) {
        if (n > 1 && continuation == null) { println("-- no page $n: the sequence has no more"); break }
        val page = kotlinx.coroutines.runBlocking { feeds.shorts(continuation) }
        val repeats = page.items.count { !seen.add(it.id) }
        total += page.items.size
        println("-- page $n: ${page.items.size} Shorts, $repeats repeated, next page ${if (page.continuation != null) "available" else "none"}")
        page.items.forEachIndexed { i, item -> println("%3d %s".format(i + 1, describeItem(item))) }
        continuation = page.continuation
    }
    println("-- total $total Shorts, $innerTubeRequests requests, $innerTubeWrites writes")
    return if (total > 0) 0 else 1
}

internal fun describeItem(item: FeedItem): String = when (item) {
    is VideoItem -> listOfNotNull(
        if (item.isLive) "LIVE" else "video",
        item.id, item.title, item.channel, item.duration, item.views, item.published,
        item.watchedPercent?.let { "watched $it%" }, item.thumbnailUrl?.substringBefore('?'),
    ).joinToString(" | ")
    is PlaylistItem -> listOfNotNull("playlist", item.id, item.title, item.subtitle, item.videoCount, item.thumbnailUrl?.substringBefore('?')).joinToString(" | ")
    is ChannelItem -> listOfNotNull("channel", item.id, item.title, item.subtitle, item.thumbnailUrl?.take(40)).joinToString(" | ")
}

