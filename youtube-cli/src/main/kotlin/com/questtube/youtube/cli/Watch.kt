package com.questtube.youtube.cli

import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.VideoItem
import com.questtube.youtube.watch.CommentsState
import com.questtube.youtube.watch.TvYouTubeWatch
import com.questtube.youtube.watch.WatchException
import kotlinx.coroutines.runBlocking

private fun videoIdArg(args: List<String>) = args.firstOrNull { !it.startsWith("--") && it.toIntOrNull() == null }

/** `watch VIDEO_ID`: details and related videos, one `next` call. */
internal fun watchCommand(args: List<String>): Int = runBlocking {
    val id = videoIdArg(args) ?: run { System.err.println("watch needs a video ID"); return@runBlocking 2 }
    val page = try { TvYouTubeWatch(innerTube()).watch(id) } catch (e: WatchException) { println("FAILED, ${e.message}"); return@runBlocking 1 }
    val d = page.details
    println("title:       ${d.title}")
    println("channel:     ${d.channel} (${d.channelId}), ${d.subscribers}, subscribed=${d.subscribed}")
    println("rating:      ${d.rating ?: "not given"}")
    println("views:       ${d.views}")
    println("published:   ${d.published}")
    println("likes:       ${d.likes}")
    println("comments:    ${d.commentCount ?: "-"}, ${when (val c = page.comments) { is CommentsState.Available -> "on"; is CommentsState.Off -> "OFF (${c.message ?: "no message"})" }}")
    println("description: ${d.description?.lineSequence()?.firstOrNull()?.take(100) ?: "-"} (${d.description?.length ?: 0} chars)")
    println("-- related: ${page.related.items.size} items, next page ${if (page.related.continuation != null) "available" else "none"}")
    page.related.items.forEachIndexed { i, item ->
        val line = when (item) {
            is VideoItem -> "video | ${item.id} | ${item.title} | ${item.channel} | ${item.duration ?: if (item.isLive) "LIVE" else "-"}"
            is PlaylistItem -> "playlist | ${item.id} | ${item.title} | ${item.videoCount}"
            else -> "${item.id} | ${item.title}"
        }
        println("%3d %s".format(i + 1, line))
    }
    if (page.related.items.size >= 10) 0 else 1
}

/** `comments VIDEO_ID [--pages N]`: one `next` call for the token, then up to N comment pages (at most 3). */
internal fun commentsCommand(args: List<String>): Int = runBlocking {
    val id = videoIdArg(args) ?: run { System.err.println("comments needs a video ID"); return@runBlocking 2 }
    val pages = (args.indexOf("--pages").takeIf { it >= 0 }?.let { args.getOrNull(it + 1)?.toIntOrNull() } ?: 1).coerceIn(1, 3)
    val watch = TvYouTubeWatch(innerTube())
    val state = try { watch.watch(id).comments } catch (e: WatchException) { println("FAILED, ${e.message}"); return@runBlocking 1 }
    var token = when (state) {
        is CommentsState.Off -> { println("comments are off: ${state.message ?: "(no message from YouTube)"}"); return@runBlocking 0 }
        is CommentsState.Available -> state.firstPage
    }
    var total = 0
    for (n in 1..pages) {
        val page = watch.comments(token)
        println("-- comments page $n: ${page.comments.size}, next page ${if (page.continuation != null) "available" else "none"}")
        page.comments.forEach { c ->
            println("  ${c.author} · ${c.published} · ${c.likes ?: 0} likes · ${c.replyCount} replies")
            println("    ${c.text.replace('\n', ' ').take(140)}")
        }
        total += page.comments.size
        token = page.continuation ?: break
    }
    println("-- total $total comments")
    if (total >= 10) 0 else 1
}
