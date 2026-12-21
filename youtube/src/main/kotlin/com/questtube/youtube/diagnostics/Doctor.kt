package com.questtube.youtube.diagnostics

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.actions.TvYouTubeActions
import com.questtube.youtube.actions.WriteGuard
import com.questtube.youtube.auth.AccountInfoClient
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.youtube.feeds.ChannelItem
import com.questtube.youtube.feeds.Feed
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.history.TvPlayerScript
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.streams.AndroidVrResolver
import com.questtube.youtube.streams.HlsPlaylistParser
import com.questtube.youtube.streams.NewPipeResolver
import com.questtube.youtube.streams.StreamResolver
import com.questtube.youtube.watch.CommentsState
import com.questtube.youtube.watch.TvYouTubeWatch
import kotlinx.coroutines.delay

/** One doctor line: a capability, whether it worked, and what was seen or what failed. */
data class DoctorLine(val name: String, val pass: Boolean, val detail: String) {
    override fun toString() = "%s  %-22s %s".format(if (pass) "PASS" else "FAIL", name, detail)
}

/**
 * The read-only checks (P1-10, P3-10): every `:youtube` read capability once, one line each. About 25
 * requests, one at a time with [pauseMs] between lines. Shared by the bench's `doctor` and the app's
 * `doctor` debug command, and later the app's diagnostics page (P7-2). Writes stay in the bench.
 */
class Doctor(
    private val auth: YouTubeAuth,
    private val innerTube: InnerTube,
    /** The test account's handle, when known; the sign-in line says whether it matches. */
    private val testAccount: String? = null,
    private val pauseMs: Long = 800,
) {
    /** Runs every check, reports each line as it finishes, and returns how many failed. */
    suspend fun run(report: (DoctorLine) -> Unit): Int {
        val feeds = TvYouTubeFeeds(innerTube, cacheMs = 0)
        val watch = TvYouTubeWatch(innerTube)
        var failed = 0

        suspend fun line(name: String, check: suspend () -> String) {
            val result = try {
                DoctorLine(name, true, check())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failed++
                DoctorLine(name, false, "${e.javaClass.simpleName}: ${e.message?.take(140)}")
            }
            report(result)
            delay(pauseMs)
        }
        fun need(ok: Boolean, what: () -> String) { if (!ok) throw IllegalStateException(what()) }

        line("sign-in") {
            need(auth.isSignedIn()) { "not signed in" }
            val info = AccountInfoClient(innerTube).fetch()
            val match = testAccount != null && info.handle.equals(testAccount, ignoreCase = true)
            "TV token works, account ${info.handle ?: "?"}${if (match) " (test account)" else ""}"
        }
        for ((name, feed) in listOf("home" to Feed.HOME, "subscriptions" to Feed.SUBSCRIPTIONS, "history" to Feed.HISTORY,
            "watch later" to Feed.WATCH_LATER, "liked" to Feed.LIKED)) {
            line(name) {
                val page = feeds.feed(feed)
                need(page.items.isNotEmpty()) { "no items" }
                "${page.items.size} items${if (page.continuation != null) ", has a next page" else ""}"
            }
        }
        line("shorts") {
            val page = feeds.shorts()
            need(page.items.isNotEmpty()) { "no Shorts" }
            "${page.items.size} Shorts${if (page.continuation != null) ", has a next page" else ""}"
        }
        line("channels") {
            val channels = feeds.feed(Feed.CHANNELS).items.filterIsInstance<ChannelItem>()
            need(channels.isNotEmpty()) { "no subscribed channels" }
            "${channels.size} channels"
        }
        var firstPlaylist: String? = null
        line("playlists") {
            val lists = feeds.feed(Feed.PLAYLISTS).items.filterIsInstance<PlaylistItem>()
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
        line("playlist options") {
            // Read-only; the guard is never asked, since nothing is written.
            val options = TvYouTubeActions(innerTube, WriteGuard { error("no writes in doctor") }).playlistOptions(Targets.VIDEO)
            need(options.any { o -> o.playlistId == "WL" }) { "Watch later not offered" }
            "${options.size} playlists, ${options.count { o -> o.contains }} hold the video"
        }
        var commentsToken: String? = null
        line("watch") {
            val w = watch.watch(Targets.VIDEO)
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
            val c = feeds.channel(Targets.CHANNEL)
            need(c.title != null) { "no header" }
            val uploads = c.uploads ?: throw IllegalStateException("no uploads shelf")
            need(uploads.items.isNotEmpty()) { "uploads shelf empty" }
            "header, ${c.shelves.size} shelves, ${uploads.items.size} uploads"
        }
        line("search") {
            val page = feeds.search(Targets.QUERY)
            need(page.items.isNotEmpty()) { "no results" }
            "${page.items.size} results"
        }
        // Issue #36: one filter is enough to show YouTube still reads the search `params`.
        line("search filters") {
            val videos = feeds.search(Targets.QUERY, filters = com.questtube.youtube.feeds.SearchFilters(format = com.questtube.youtube.feeds.SearchFormat.VR180))
                .items.filterIsInstance<com.questtube.youtube.feeds.VideoItem>()
            need(videos.isNotEmpty()) { "no results" }
            val badged = videos.count { it.immersive == com.questtube.youtube.streams.ProjectionShape.VR180 }
            need(badged * 2 > videos.size) { "the VR180 filter was not applied: $badged of ${videos.size} results are VR180" }
            "VR180 filter: $badged of ${videos.size} results are VR180"
        }
        line("suggestions") {
            val s = feeds.suggestions(Targets.QUERY.dropLast(3))
            need(s.isNotEmpty()) { "none" }
            "${s.size} suggestions"
        }
        for (r in listOf<StreamResolver>(AndroidVrResolver(innerTube), NewPipeResolver())) {
            line("resolve ${r.name}") {
                val s = r.resolve(Targets.PLAIN_1080P)
                val top = s.video.filter { f -> f.url != null && !f.needsSignatureSolving }.maxByOrNull { f -> f.height ?: 0 }
                    ?: throw IllegalStateException("no video format with a URL")
                need(s.audio.any { f -> f.url != null }) { "no audio format with a URL" }
                "top ${top.height}p ${top.codec}, ${s.formats.size} formats"
            }
        }
        line("live") {
            val s = AndroidVrResolver(innerTube).resolve(Targets.LIVE)
            val hls = s.hlsManifestUrl ?: throw IllegalStateException("no HLS manifest (is the live test stream still up?)")
            val variants = HlsPlaylistParser.master(innerTube.getText(ClientProfiles.ANDROID_VR, hls), hls)
            need(variants.isNotEmpty()) { "master playlist has no variants" }
            "${variants.size} variants, top ${variants.maxOf { v -> v.height ?: 0 }}p"
        }
        line("TV player script") {
            val info = TvPlayerScript(innerTube).info()
            "player ${info.playerId}, signature timestamp found"
        }
        line("projection") {
            val p = com.questtube.youtube.history.TvPlayer(innerTube, TvPlayerScript(innerTube)).fetch(Targets.SPHERE_360).projection
            need(p.shape == com.questtube.youtube.streams.ProjectionShape.SPHERE_360) { "360 test video read as $p" }
            "360 test video reads as $p"
        }
        return failed
    }

    /** Videos and channels the doctor reads. From `planning/test-videos.md`. */
    object Targets {
        const val VIDEO = "dQw4w9WgXcQ"           // like/save target, has comments
        const val PLAIN_1080P = "9bZkp7q19f0"
        const val LIVE = "rFZHOHl-L8A"
        const val CHANNEL = "UCuAXFkgsw1L7xaCfnd5JJOw"
        const val QUERY = "rick astley"
        const val SPHERE_360 = "tR8ZtyhSDYw"     // 360 mono
    }
}
