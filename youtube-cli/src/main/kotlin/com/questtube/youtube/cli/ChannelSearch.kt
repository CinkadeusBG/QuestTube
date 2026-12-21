package com.questtube.youtube.cli

import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.SearchFilters
import com.questtube.youtube.feeds.SearchFormat
import com.questtube.youtube.feeds.SearchSort
import com.questtube.youtube.feeds.SearchUploaded
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.feeds.VideoItem
import com.questtube.youtube.innertube.InnerTubeException
import com.questtube.youtube.streams.ProjectionShape
import kotlinx.coroutines.runBlocking

private fun positional(args: List<String>) = args.filter { !it.startsWith("--") && it.toIntOrNull() == null }
private fun pagesArg(args: List<String>) =
    (args.indexOf("--pages").takeIf { it >= 0 }?.let { args.getOrNull(it + 1)?.toIntOrNull() } ?: 1).coerceIn(1, 3)

private fun printItems(items: List<FeedItem>, describe: (FeedItem) -> String = ::describeItem) =
    items.forEachIndexed { i, item -> println("%3d %s".format(i + 1, describe(item))) }

/** `channel CHANNEL_ID [--more]`: header, shelves, and the uploads. `--more` fetches one more page of uploads. */
internal fun channelCommand(args: List<String>): Int = runBlocking {
    val id = positional(args).firstOrNull() ?: run { System.err.println("channel needs a channel ID (UC…)"); return@runBlocking 2 }
    val feeds = TvYouTubeFeeds(innerTube())
    val c = feeds.channel(id)
    println("channel:     ${c.title} ${c.handle ?: ""}, ${c.subscribers}, subscribed=${c.subscribed}")
    println("avatar:      ${c.avatarUrl?.take(60)}…")
    println("description: ${c.description?.take(100) ?: "-"}")
    println("-- shelves: " + c.shelves.joinToString(" | ") { "${it.title} (${it.items.size})" })
    val uploads = c.uploads ?: run { println("-- no uploads shelf"); return@runBlocking 1 }
    println("-- uploads: ${uploads.items.size} items, more ${if (uploads.continuation != null) "available" else "none"}")
    printItems(uploads.items)
    if ("--more" in args && uploads.continuation != null) {
        val more = feeds.channelShelf(uploads.continuation!!)
        println("-- uploads, next part: ${more.items.size} items")
        printItems(more.items)
        val repeated = more.items.count { m -> uploads.items.any { it.id == m.id } }
        println("-- next part repeats $repeated of ${more.items.size}")
    }
    if (uploads.items.isNotEmpty()) 0 else 1
}

/** The value after [flag], which [positional] must then skip. */
private fun option(args: List<String>, flag: String) = args.indexOf(flag).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }

private inline fun <reified E : Enum<E>> choice(value: String?, what: String): E? {
    if (value == null) return null
    return enumValues<E>().firstOrNull { it.name.equals(value.replace('-', '_'), ignoreCase = true) }
        ?: throw IllegalArgumentException("unknown $what '$value': one of " + enumValues<E>().joinToString(", ") { it.name.lowercase() })
}

/** Videos say what the filters are about: the badge, and whether it is live. */
private fun describeResult(item: FeedItem): String =
    ((item as? VideoItem)?.immersive?.takeIf { it != ProjectionShape.FLAT }?.let { "[$it] " } ?: "") + describeItem(item)

/**
 * `search QUERY... [--pages N] [--sort S] [--format F] [--uploaded U] [--params RAW]` (issue #36).
 * `--params` sends hand-made filter params once, to see what YouTube honours; it cannot be paged.
 */
internal fun searchCommand(args: List<String>): Int = runBlocking {
    val flags = listOf("--sort", "--format", "--uploaded", "--params")
    val values = flags.mapNotNull { option(args, it) }
    val query = positional(args).filter { it !in values }.joinToString(" ").ifBlank { System.err.println("search needs a query"); return@runBlocking 2 }
    val filters = try {
        SearchFilters(
            sort = choice<SearchSort>(option(args, "--sort"), "sort") ?: SearchSort.RELEVANCE,
            format = choice<SearchFormat>(option(args, "--format"), "format") ?: SearchFormat.ANY,
            uploaded = choice<SearchUploaded>(option(args, "--uploaded"), "uploaded") ?: SearchUploaded.ANY,
        )
    } catch (e: IllegalArgumentException) { System.err.println(e.message); return@runBlocking 2 }
    val feeds = TvYouTubeFeeds(innerTube())
    option(args, "--params")?.let { raw ->
        val page = feeds.searchWithParams(query, raw)
        println("-- results with params $raw: ${page.items.size} items")
        printItems(page.items, ::describeResult)
        return@runBlocking if (page.items.isNotEmpty()) 0 else 1
    }
    println("-- filters ${filters.key}, params ${filters.params ?: "none"}")
    var continuation: String? = null
    var total = 0
    for (n in 1..pagesArg(args)) {
        if (n > 1 && continuation == null) { println("-- no page $n"); break }
        val page = feeds.search(query, continuation, filters)
        println("-- results page $n: ${page.items.size} items, next page ${if (page.continuation != null) "available" else "none"}")
        printItems(page.items, ::describeResult)
        total += page.items.size
        continuation = page.continuation
    }
    if (total > 0) 0 else 1
}

/** `suggest QUERY...` */
internal fun suggestCommand(args: List<String>): Int = runBlocking {
    val query = positional(args).joinToString(" ").ifBlank { System.err.println("suggest needs a query"); return@runBlocking 2 }
    val list = try { TvYouTubeFeeds(innerTube()).suggestions(query) } catch (e: InnerTubeException) { println("FAILED, ${e.message}"); return@runBlocking 1 }
    println("-- ${list.size} suggestions")
    list.forEach { println("  $it") }
    if (list.isNotEmpty()) 0 else 1
}
