package com.questtube.youtube.cli

import com.questtube.youtube.actions.TestAccountWriteGuard
import com.questtube.youtube.actions.TvYouTubeActions
import com.questtube.youtube.actions.WriteGuard
import com.questtube.youtube.actions.WriteRefusedException
import com.questtube.youtube.auth.AccountInfoClient
import com.questtube.youtube.auth.FileTokenStore
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.youtube.feeds.Feed
import com.questtube.youtube.feeds.TileFeedback
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.feeds.VideoItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/**
 * `feedback-menu [--capture]` (issues #20, #21), read-only: which Home tiles offer "Not interested" and
 * "Don't recommend channel", inline or through `get_panel`. One `get_panel` call for the first tile that
 * needs it, to show its menu holds the tokens. Two requests in all. No token is printed.
 */
internal fun feedbackMenuCommand(args: List<String>): Int = runBlocking {
    val it = innerTube()
    val actions = TvYouTubeActions(it, WriteGuard { throw WriteRefusedException("read-only command") })
    val videos = TvYouTubeFeeds(it, cacheMs = 0).feed(Feed.HOME).items.filterIsInstance<VideoItem>()
    val inline = videos.filter { v -> v.feedback is TileFeedback.Tokens }
    val panel = videos.filter { v -> v.feedback is TileFeedback.Panel }
    println("home: ${videos.size} videos; ${inline.size} carry the menu inline, ${panel.size} through get_panel, ${videos.size - inline.size - panel.size} offer none")
    for (v in inline.take(3)) println("  inline ${v.id} | ${v.feedback}")
    val first = panel.firstOrNull()
    var code = 0
    if (first != null) {
        delay(1000)
        val tokens = actions.feedbackTokens(first.feedback!!)
        println("  get_panel ${first.id} | not interested ${if (tokens.notInterested != null) "found" else "MISSING"}, don't recommend channel ${if (tokens.dontRecommendChannel != null) "found" else "MISSING"}")
        if (tokens.notInterested == null) code = 1
        if ("--capture" in args) {
            capture("get_panel-context_menu.json", it.call(com.questtube.youtube.ClientProfiles.TV, "get_panel",
                kotlinx.serialization.json.buildJsonObject {
                    put("panelId", kotlinx.serialization.json.JsonPrimitive(com.questtube.youtube.feeds.FeedbackMenu.PANEL_ID))
                    put("params", kotlinx.serialization.json.JsonPrimitive((first.feedback as TileFeedback.Panel).params))
                }).raw)
        }
    }
    println("-- InnerTube requests sent: $innerTubeRequests, of them writes: $innerTubeWrites")
    code
}

/**
 * `not-interested [VIDEO_ID] [--capture]` and `dont-recommend [VIDEO_ID] [--capture]` (issues #20, #21): a
 * write on the test account only, refused on any other before anything is sent.
 *
 * It takes the video from Home's first page: the given one, else the first that offers the action. It
 * cannot be undone from here: the TV client's menu carries no undo token (the web client's does), so this
 * write stays on the test account, as history reports do (P1-9). Run it rarely.
 */
internal fun feedbackWriteCommand(cmd: String, args: List<String>): Int = runBlocking {
    val wanted = args.firstOrNull { !it.startsWith("--") }
    val auth = YouTubeAuth(FileTokenStore())
    val it = innerTube(auth)
    val guard = TestAccountWriteGuard(BenchConfig.load().testAccount, auth::isSignedIn) { AccountInfoClient(it).fetch() }
    try {
        guard.check()
    } catch (e: WriteRefusedException) {
        println("$cmd | REFUSED: ${e.message}")
        return@runBlocking 1
    }
    val actions = TvYouTubeActions(it, guard)
    val channel = cmd == "dont-recommend"
    val videos = TvYouTubeFeeds(it, cacheMs = 0).feed(Feed.HOME).items.filterIsInstance<VideoItem>()
    val candidates = videos.filter { v -> v.feedback != null && (wanted == null || v.id == wanted) }
    var picked: Pair<VideoItem, String>? = null
    for (v in candidates.take(2)) { // at most two menu reads
        delay(1000)
        val tokens = actions.feedbackTokens(v.feedback!!)
        val token = if (channel) tokens.dontRecommendChannel else tokens.notInterested
        if (token != null) { picked = v to token; break }
    }
    val (video, token) = picked ?: run {
        println("$cmd | no Home tile${wanted?.let { " $it" } ?: ""} offers it; nothing written")
        return@runBlocking 1
    }
    delay(1500)
    val raw = actions.sendFeedback(token)
    val undo = Regex("\"undoToken\"").containsMatchIn(raw)
    println("$cmd ${video.id} (${video.channel ?: "?"}) | sent, YouTube processed it; answer carries an undo token: ${if (undo) "yes" else "no"}")
    if ("--capture" in args) capture("feedback-$cmd.json", raw)
    delay(1500)
    val again = TvYouTubeFeeds(it, cacheMs = 0).feed(Feed.HOME).items.filterIsInstance<VideoItem>()
    val back = if (channel) again.count { v -> v.channel != null && v.channel == video.channel } else again.count { v -> v.id == video.id }
    println("$cmd ${video.id} | Home page 1 read again: ${if (back == 0) "gone" else "still shows $back"}")
    println("-- InnerTube requests sent: $innerTubeRequests, of them writes: $innerTubeWrites")
    0
}
