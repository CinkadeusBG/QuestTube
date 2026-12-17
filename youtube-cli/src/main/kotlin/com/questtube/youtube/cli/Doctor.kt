package com.questtube.youtube.cli

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.auth.AccountInfoClient
import com.questtube.youtube.auth.FileTokenStore
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.youtube.feeds.Feed
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.feeds.VideoItem
import com.questtube.youtube.history.TvPlayerScript
import com.questtube.youtube.streams.AndroidVrResolver
import com.questtube.youtube.streams.HlsPlaylistParser
import com.questtube.youtube.streams.NewPipeResolver
import com.questtube.youtube.streams.StreamResolver
import com.questtube.youtube.watch.CommentsState
import com.questtube.youtube.watch.TvYouTubeWatch
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/** Videos and channels the doctor reads. From `planning/test-videos.md`. */
private object DoctorTargets {
    const val VIDEO = "dQw4w9WgXcQ"           // like/save target, has comments
    const val PLAIN_1080P = "9bZkp7q19f0"
    const val LIVE = "rFZHOHl-L8A"
    const val CHANNEL = "UCuAXFkgsw1L7xaCfnd5JJOw"
    const val QUERY = "rick astley"
    /** `report-play` needs a video that is not already first in history; it takes whichever of these is not. */
    val HISTORY = listOf("9bZkp7q19f0", "xeXV1KoX034")
}

/**
 * `doctor [--writes]` (P1-10): every `:youtube` capability once, one line each, PASS or FAIL with the
 * failing part named. Read-only by default: about 25 requests, one at a time with a pause between lines.
 * `--writes` adds the P1-8 round trips and the P1-9 history report on the test account, behind the same
 * guard as the single commands. Exits non-zero if any line fails.
 */
internal fun doctorCommand(args: List<String>): Int = runBlocking {
    val auth = YouTubeAuth(FileTokenStore())
    val it = innerTube(auth)
    val feeds = TvYouTubeFeeds(it, cacheMs = 0)
    val watch = TvYouTubeWatch(it)
    var failed = 0

    suspend fun line(name: String, check: suspend () -> String) {
        val result = try {
            "PASS  %-22s %s".format(name, check())
        } catch (e: Exception) {
            failed++
            "FAIL  %-22s %s: %s".format(name, e.javaClass.simpleName, e.message?.take(140))
        }
        println(result)
        delay(800)
    }
    fun need(ok: Boolean, what: () -> String) { if (!ok) throw IllegalStateException(what()) }

    line("sign-in") {
        need(auth.isSignedIn()) { "not signed in; run signin" }
        val info = AccountInfoClient(it).fetch()
        val named = BenchConfig.load().testAccount
        "TV token works, account ${info.handle ?: "?"}${if (named != null && info.handle.equals(named, true)) " (test account)" else ""}"
    }
    for ((name, feed) in listOf("home" to Feed.HOME, "subscriptions" to Feed.SUBSCRIPTIONS, "history" to Feed.HISTORY,
        "watch later" to Feed.WATCH_LATER, "liked" to Feed.LIKED)) {
        line(name) {
            val page = feeds.feed(feed)
            need(page.items.isNotEmpty()) { "no items" }
            "${page.items.size} items${if (page.continuation != null) ", has a next page" else ""}"
        }
    }
    var firstPlaylist: String? = null
    line("playlists") {
        val page = feeds.feed(Feed.PLAYLISTS)
        val lists = page.items.filterIsInstance<PlaylistItem>()
        need(lists.isNotEmpty()) { "no playlists" }
        firstPlaylist = lists.firstOrNull { p -> p.id.startsWith("PL") }?.id
        "${lists.size} playlists"
    }
    line("playlist") {
        val id = firstPlaylist ?: throw IllegalStateException("no PL playlist on the account to open")
        val page = feeds.playlist(id)
        need(page.items.isNotEmpty()) { "playlist empty" }
        "${page.items.size} videos"
    }
    var commentsToken: String? = null
    line("watch") {
        val w = watch.watch(DoctorTargets.VIDEO)
        need(w.details.title.isNotBlank()) { "no title" }
        need(w.related.items.isNotEmpty()) { "no related videos" }
        commentsToken = (w.comments as? CommentsState.Available)?.firstPage
        "title, channel ${w.details.channel != null}, likes ${w.details.likes != null}, ${w.related.items.size} related"
    }
    line("comments") {
        val token = commentsToken ?: throw IllegalStateException("watch page offered no comments")
        val page = watch.comments(token)
        need(page.comments.isNotEmpty()) { "no comments" }
        "${page.comments.size} comments${if (page.continuation != null) ", has a next page" else ""}"
    }
    line("channel") {
        val c = feeds.channel(DoctorTargets.CHANNEL)
        need(c.title != null) { "no header" }
        val uploads = c.uploads ?: throw IllegalStateException("no uploads shelf")
        need(uploads.items.isNotEmpty()) { "uploads shelf empty" }
        "header, ${c.shelves.size} shelves, ${uploads.items.size} uploads"
    }
    line("search") {
        val page = feeds.search(DoctorTargets.QUERY)
        need(page.items.isNotEmpty()) { "no results" }
        "${page.items.size} results"
    }
    line("suggestions") {
        val s = feeds.suggestions(DoctorTargets.QUERY.dropLast(3))
        need(s.isNotEmpty()) { "none" }
        "${s.size} suggestions"
    }
    for (r in listOf<StreamResolver>(AndroidVrResolver(it), NewPipeResolver())) {
        line("resolve ${r.name}") {
            val s = r.resolve(DoctorTargets.PLAIN_1080P)
            val top = s.video.filter { f -> f.url != null && !f.needsSignatureSolving }.maxByOrNull { f -> f.height ?: 0 }
                ?: throw IllegalStateException("no video format with a URL")
            need(s.audio.any { f -> f.url != null }) { "no audio format with a URL" }
            "top ${top.height}p ${top.codec}, ${s.formats.size} formats"
        }
    }
    line("live") {
        val s = AndroidVrResolver(it).resolve(DoctorTargets.LIVE)
        val hls = s.hlsManifestUrl ?: throw IllegalStateException("no HLS manifest (is the live test stream still up?)")
        val variants = HlsPlaylistParser.master(it.getText(ClientProfiles.ANDROID_VR, hls), hls)
        need(variants.isNotEmpty()) { "master playlist has no variants" }
        "${variants.size} variants, top ${variants.maxOf { v -> v.height ?: 0 }}p"
    }
    line("TV player script") {
        val info = TvPlayerScript(it).info()
        "player ${info.playerId}, signature timestamp found"
    }

    if ("--writes" in args) {
        println("-- writes, on the test account only")
        for ((cmd, target) in listOf("like" to DoctorTargets.VIDEO, "subscribe" to DoctorTargets.CHANNEL, "save" to DoctorTargets.VIDEO)) {
            val code = roundTrip(cmd, target)
            println("%s  %-22s".format(if (code == 0) "PASS" else "FAIL", "$cmd round trip"))
            if (code != 0) failed++
            delay(1500)
        }
        val first = (feeds.feed(Feed.HISTORY).items.firstOrNull() as? VideoItem)?.id
        val target = DoctorTargets.HISTORY.first { v -> v != first }
        val code = reportPlay(target)
        println("%s  %-22s".format(if (code == 0) "PASS" else "FAIL", "history report"))
        if (code != 0) failed++
    }

    println("-- ${if (failed == 0) "all lines pass" else "$failed failed"}; InnerTube requests sent: $innerTubeRequests, of them writes: $innerTubeWrites")
    if (failed == 0) 0 else 1
}
