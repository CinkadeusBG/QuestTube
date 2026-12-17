package com.questtube.youtube.cli

import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.innertube.InnerTubeException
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

/** `search QUERY... [--pages N]` */
internal fun searchCommand(args: List<String>): Int = runBlocking {
    val query = positional(args).joinToString(" ").ifBlank { System.err.println("search needs a query"); return@runBlocking 2 }
    val feeds = TvYouTubeFeeds(innerTube())
    var continuation: String? = null
    var total = 0
    for (n in 1..pagesArg(args)) {
        if (n > 1 && continuation == null) { println("-- no page $n"); break }
        val page = feeds.search(query, continuation)
        println("-- results page $n: ${page.items.size} items, next page ${if (page.continuation != null) "available" else "none"}")
        printItems(page.items)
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
