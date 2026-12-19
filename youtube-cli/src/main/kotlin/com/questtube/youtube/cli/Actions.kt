package com.questtube.youtube.cli

import com.questtube.youtube.actions.TestAccountWriteGuard
import com.questtube.youtube.actions.TvYouTubeActions
import com.questtube.youtube.actions.WriteRefusedException
import com.questtube.youtube.auth.AccountInfoClient
import com.questtube.youtube.auth.FileTokenStore
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.youtube.feeds.Feed
import com.questtube.youtube.feeds.VideoItem
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.watch.Rating
import com.questtube.youtube.watch.TvYouTubeWatch
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/** A write and its undo, with the read that shows which state the account is in. */
private class RoundTrip(
    val what: String,
    val read: suspend () -> Boolean,
    val doIt: suspend () -> Unit,
    val undo: suspend () -> Unit,
)

/**
 * `like VIDEO_ID`, `dislike VIDEO_ID` (P5-6), `subscribe CHANNEL_ID`, `save VIDEO_ID` (P1-8),
 * `playlist-add PLAYLIST_ID VIDEO_ID` (issue #6).
 *
 * Each is a round trip on the test account: read, write, read back, undo, read back. The undo runs even
 * when the first read-back fails. The guard is asked before anything else, so on any account but the
 * named test account the command refuses having sent no write, and signed out it sends nothing at all.
 * A state that is already set is left alone, since undoing it would change the account.
 */
internal fun writeCommand(cmd: String, args: List<String>): Int = runBlocking {
    val ids = args.filter { !it.startsWith("--") }
    val target = (if (cmd == "playlist-add") ids.takeIf { it.size == 2 }?.joinToString(" ") else ids.firstOrNull())
        ?: run { System.err.println("$cmd needs an ID"); return@runBlocking 2 }
    val code = roundTrip(cmd, target)
    println("-- InnerTube requests sent: $innerTubeRequests, of them writes: $innerTubeWrites")
    code
}

internal suspend fun roundTrip(cmd: String, target: String): Int {
    val auth = YouTubeAuth(FileTokenStore())
    val it = innerTube(auth)
    val guard = TestAccountWriteGuard(BenchConfig.load().testAccount, auth::isSignedIn) { AccountInfoClient(it).fetch() }
    try {
        guard.check()
    } catch (e: WriteRefusedException) {
        println("$cmd $target | REFUSED: ${e.message}")
        return 1
    }
    val actions = TvYouTubeActions(it, guard)
    val feeds = TvYouTubeFeeds(it, cacheMs = 0)
    suspend fun firstPageHas(feed: Feed, id: String) =
        feeds.feed(feed).items.any { item -> item is VideoItem && item.id == id }
    val trip = when (cmd) {
        "like" -> RoundTrip("liked", { firstPageHas(Feed.LIKED, target) }, { actions.like(target) }, { actions.removeLike(target) })
        // A dislike shows in no feed; the video's own `next` response reports it.
        "dislike" -> RoundTrip("disliked", { TvYouTubeWatch(it).watch(target).details.rating == Rating.DISLIKE },
            { actions.dislike(target) }, { actions.removeLike(target) })
        "subscribe" -> RoundTrip("subscribed", { feeds.channel(target).subscribed == true },
            { actions.subscribe(target) }, { actions.unsubscribe(target) })
        "save" -> RoundTrip("in Watch later", { firstPageHas(Feed.WATCH_LATER, target) },
            { actions.saveToWatchLater(target) }, { actions.removeFromWatchLater(target) })
        // `playlist-add PLAYLIST_ID VIDEO_ID`: the target is "PLAYLIST_ID VIDEO_ID".
        "playlist-add" -> {
            val (list, video) = target.split(' ')
            // Read from the playlist itself: the dialog's "holds it" flag lags a removal by some seconds.
            RoundTrip("in $list", { feeds.playlist(list).items.any { item -> item is VideoItem && item.id == video } },
                { actions.addToPlaylist(list, video) }, { actions.removeFromPlaylist(list, video) })
        }
        else -> error(cmd)
    }

    val before = trip.read()
    if (before) {
        println("$cmd $target | already ${trip.what}; left alone, nothing written")
        return 1
    }
    println("$cmd $target | before: not ${trip.what}")
    var ok = true
    try {
        pause()
        trip.doIt()
        val after = readBack(trip, expected = true)
        println("$cmd $target | after write: ${if (after) trip.what else "NOT ${trip.what}"} ${if (after) "OK" else "FAIL"}")
        ok = after
    } finally {
        pause()
        trip.undo()
        val undone = readBack(trip, expected = false)
        println("$cmd $target | after undo: ${if (undone) "not ${trip.what}" else "STILL ${trip.what}"} ${if (undone) "OK" else "FAIL"}")
        ok = ok && undone
    }
    return if (ok) 0 else 1
}

/** Reads once, and once more after a short wait if the account has not caught up. Never more. */
private suspend fun readBack(trip: RoundTrip, expected: Boolean): Boolean {
    pause()
    if (trip.read() == expected) return true
    delay(4000)
    return trip.read() == expected
}

private suspend fun pause() = delay(1500)

/** `playlist-options VIDEO_ID`: the "Save to playlist" list, read-only. */
internal fun playlistOptionsCommand(args: List<String>): Int = runBlocking {
    val video = args.firstOrNull { !it.startsWith("--") } ?: run { System.err.println("needs a VIDEO_ID"); return@runBlocking 2 }
    val actions = TvYouTubeActions(innerTube(), com.questtube.youtube.actions.WriteGuard { throw WriteRefusedException("read-only command") })
    val options = actions.playlistOptions(video)
    options.forEach { o -> println("  ${if (o.contains) "[x]" else "[ ]"} ${o.playlistId} | ${o.title}") }
    println("-- ${options.size} playlists; InnerTube requests sent: $innerTubeRequests, of them writes: $innerTubeWrites")
    0
}
