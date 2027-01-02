package com.questtube

import android.util.Log
import androidx.compose.ui.platform.ComposeView
import com.meta.spatial.compose.ComposeFeature
import com.meta.spatial.compose.ComposeViewPanelRegistration
import com.meta.spatial.core.Entity
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.Vector3
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.MediaPanelRenderOptions
import com.meta.spatial.toolkit.MediaPanelSettings
import com.meta.spatial.toolkit.PixelDisplayOptions
import com.meta.spatial.toolkit.VideoSurfacePanelRegistration
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.createPanelEntity
import com.meta.spatial.vr.LocomotionSystem
import com.meta.spatial.vr.VRFeature
import com.questtube.input.BButton
import com.questtube.input.ControllerInputSystem
import com.questtube.input.ListFocus
import com.questtube.ui.PlaceholderList
import com.questtube.ui.FeedGrid
import com.questtube.ui.PlaylistDialogView
import com.questtube.ui.SearchPage
import com.questtube.ui.ChannelHeader
import com.questtube.youtube.feeds.ChannelItem
import com.questtube.youtube.feeds.ChannelPage
import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.FeedPage
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.browse.FeedPager
import com.questtube.youtube.feeds.Feed
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.feeds.VideoItem
import com.questtube.input.DebugCommands
import com.questtube.input.PlayerIntent
import com.questtube.playback.CodecProbe
import com.questtube.playback.PlaybackController
import com.questtube.playback.Recovery
import com.questtube.playback.WatchSpans
import com.questtube.playback.Failures
import com.questtube.playback.PlaybackTestRunner
import com.questtube.playback.TestVideos
import com.questtube.playback.YouTubePlayback
import com.questtube.youtube.innertube.FileVisitorStore
import com.questtube.youtube.streams.NewPipeResolver
import com.questtube.youtube.streams.ResolverChain
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.streams.AndroidVrResolver
import com.questtube.youtube.streams.StreamException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.questtube.scene.GlowFloor
import com.questtube.scene.GlowFloorSystem
import com.questtube.scene.GlowSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import coil3.request.crossfade
import com.questtube.screen.FadeInOnChange
import com.questtube.screen.FadePanel
import com.questtube.screen.PanelId
import com.questtube.screen.setFadingContent
import com.meta.spatial.toolkit.CylinderShapeOptions
import com.questtube.screen.ScreenLayout
import com.questtube.screen.ScreenLayoutSystem
import com.questtube.screen.ScreenMotionSystem
import com.questtube.ui.AccountScreen
import com.questtube.ui.SettingsScreen
import com.questtube.ui.DiagnosticsScreen
import com.questtube.screen.ScreenPlacement
import com.questtube.screen.ScreenRig
import com.questtube.auth.AccountSession
import com.questtube.auth.KeystoreTokenStore
import com.questtube.state.AppState
import com.questtube.ui.SignInScreen
import com.questtube.ui.LeftNav
import com.questtube.ui.TopBar
import com.questtube.ui.TransportBar
import com.questtube.ui.PlayerSettings
import com.questtube.ui.QualityOption
import com.questtube.ui.VideoDetailsPanel
import com.questtube.ui.DetailsActions
import com.questtube.state.Engagement
import com.questtube.youtube.watch.Rating
import com.questtube.ui.UpNextPanel
import com.questtube.ui.QueueView
import com.questtube.state.PlayQueue
import com.questtube.state.UpNext
import com.questtube.state.WatchTrail
import com.questtube.ui.WatchInfo
import com.questtube.browse.CommentPager
import com.questtube.ui.TransportSnapshot
import com.questtube.ui.TransportTime
import android.os.SystemClock
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.state.AppStore
import com.questtube.state.Intent
import com.questtube.state.Page
import com.questtube.ui.PanelPlaceholder
import com.questtube.screen.VideoFit
import com.questtube.ui.PlaceholderScreen

/**
 * Dark room with a floor and a blank screen. The screen is spawned in code.
 * There is no Spatial Editor scene.
 */
class QuestTubeActivity : AppSystemActivity() {
    private var sceneConfigured = false
    private val playback by lazy { PlaybackController(this) }
    /** Issue #52: videos that play in mono. Loaded once; keys only, never titles. */
    private val monoVideos by lazy { com.questtube.playback.MonoVideos(java.io.File(filesDir, com.questtube.playback.MonoVideos.FILE_NAME)) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    // The visitor ID outlives the process: a fresh install's first request is refused without one (P2-2).
    // Tokens encrypted under a Keystore key (P3-3). Signed-in profiles (TV) get a fresh access token.
    private val activeTokens by lazy { KeystoreTokenStore(java.io.File(filesDir, "tokens.bin")) }
    private val auth by lazy { YouTubeAuth(activeTokens) }
    /** The other signed-in accounts (P7-0), one encrypted file each. */
    private val shelf by lazy { com.questtube.auth.AccountShelf(java.io.File(filesDir, "accounts"), activeTokens) { KeystoreTokenStore(it) } }
    /** The saved accounts not in use, as Settings and the sign-in screen list them. */
    private val savedAccounts = androidx.compose.runtime.mutableStateOf<List<com.questtube.auth.AccountShelf.Saved>>(emptyList())
    /** Counts account changes; the screen's pages are rebuilt on each (P7-0). */
    private val accountEpoch = androidx.compose.runtime.mutableIntStateOf(0)
    /** The handle of the account in use, as Settings shows it. */
    private val activeHandle = androidx.compose.runtime.mutableStateOf<String?>(null)
    /** Requests sent to YouTube's API since the app started. A number only: it shows that a file from a media server sends none (R43). */
    private val innerTubeRequests = java.util.concurrent.atomic.AtomicInteger()
    private val innerTube by lazy {
        InnerTube(
            http = okhttp3.OkHttpClient.Builder().addInterceptor { chain -> innerTubeRequests.incrementAndGet(); chain.proceed(chain.request()) }.build(),
            accessToken = { auth.accessToken() }, visitor = FileVisitorStore(java.io.File(filesDir, "visitor.json")),
        )
    }
    private val account by lazy { AccountSession(auth, innerTube, store, scope, shelf, ::refreshAccounts, ::forgetAccountData) }

    /** The account in use changes: drop its pages and feed cache, and rebuild the screen's pages (P7-0). */
    private fun forgetAccountData() {
        watchedHere.clear()
        leftAtMs.clear()
        chosenTile = null
        pagers.clear()
        grids.clear()
        channelPages.clear()
        playlistEdits.forget()
        tileFeedback.close()
        feeds.invalidate()
        accountEpoch.value++
    }

    /** Reads the saved accounts and the one in use again, for the screens that list them. */
    private fun refreshAccounts() {
        scope.launch {
            val (saved, handle) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { account.savedAccounts() to auth.storedHandle() }
            savedAccounts.value = saved
            activeHandle.value = handle
        }
    }
    // D1, 17 Dec 2026: NewPipe first. Android VR URLs are refused past about a minute of media (P2-3).
    private val resolver by lazy { ResolverChain(listOf(NewPipeResolver(), AndroidVrResolver(innerTube))) }
    private val youTubePlayback by lazy { YouTubePlayback(playback, resolver) }
    private val feeds by lazy { TvYouTubeFeeds(innerTube) }
    private val watchApi by lazy { com.questtube.youtube.watch.TvYouTubeWatch(innerTube) }
    private val actionsApi by lazy { com.questtube.youtube.actions.TvYouTubeActions(innerTube, writeGuard) }
    /** The thumbnails' Watch later and playlist buttons, and their dialog (issues #6, #7). */
    private val playlistEdits by lazy {
        com.questtube.browse.PlaylistEdits(scope, { actionsApi }, log = { Log.i(QuestLog.tag("Actions"), it) },
            onChanged = ::playlistChanged, onError = ::onBrowseError)
    }

    /**
     * A playlist was written. A removed video leaves the playlist's page at once, where it stays and keeps
     * its place (your request, 18 Dec 2026); an added one shows when the page loads fresh. A playlist being
     * played through is left alone, so the queue does not shift under the video playing.
     */
    private fun playlistChanged(playlistId: String, videoId: String, added: Boolean) {
        feeds.invalidate()
        // Issue #40: Watch later ticked in the list while watching shows on the card's button at once.
        if (playlistId == com.questtube.youtube.actions.YouTubeActions.WATCH_LATER && (store.state.value as? AppState.Watching)?.videoId == videoId &&
            com.questtube.state.Engagement.Kind.SAVE !in engagement.value.pending) engagement.value = engagement.value.copy(saved = added)
        val id = playlistId.removePrefix("VL")
        // Watch later has its own page, and opens as a playlist from the Playlists page too.
        val keys = listOf("playlist:$id") + if (id == com.questtube.youtube.actions.YouTubeActions.WATCH_LATER) listOf(WATCH_LATER_KEY) else emptyList()
        for (key in keys) {
            if (playQueue.value?.sourceKey == key) continue
            val pager = pagers[key]
            if (!added && pager != null) pager.remove(videoId)
            else { pagers.remove(key); grids.remove(key) }
        }
    }

    /** "Not interested" and "Don't recommend channel" on the thumbnails (issues #20, #21). */
    private val tileFeedback by lazy {
        com.questtube.browse.TileFeedbackEdits(scope, { actionsApi }, log = { Log.i(QuestLog.tag("Actions"), it) },
            onDone = ::hidden, onError = ::onBrowseError)
    }

    /**
     * YouTube took a "Not interested" or "Don't recommend channel". The video, or every video of its channel,
     * leaves the page it was hidden from, Home, and search results, at once and without a reload; the pagers
     * keep them counted as seen, so a later page cannot bring them back. Your own lists (Subscriptions,
     * History, Watch later, Liked, playlists) are left alone, as is a list being played through.
     */
    private fun hidden(video: VideoItem, kind: com.questtube.browse.HideKind) {
        feeds.invalidate()
        val current = pageOnShow()?.let(::sourceFor)?.key
        val match: (FeedItem) -> Boolean = when (kind) {
            com.questtube.browse.HideKind.NOT_INTERESTED -> { item -> item.id == video.id }
            com.questtube.browse.HideKind.CHANNEL -> { item -> item.id == video.id || (video.channel != null && (item as? VideoItem)?.channel == video.channel) }
        }
        for ((key, pager) in pagers) {
            if (playQueue.value?.sourceKey == key) continue
            if (key == current || key == Feed.HOME.name.lowercase() || key.startsWith("search:")) pager.removeAll(match)
        }
    }

    /** B or Back: closes a dialog over the page when one is open, else goes to the store. */
    private fun back(i: Intent) {
        when {
            sleepDialog.value -> closeSleepDialog()
            playlistEdits.closeDialog() -> Log.i(QuestLog.tag("Actions"), "playlist dialog closed")
            tileFeedback.close() -> Log.i(QuestLog.tag("Actions"), "hide dialog closed")
            else -> store.dispatch(i)
        }
    }
    /** Debug: the next write is refused before anything is sent, to show the rollback (P5-6). */
    @Volatile private var failNextWrite = false

    /**
     * P7-7 (your sign-off, 18 Dec 2026): the release build writes (likes, subscribes, saves, history) on
     * whichever account is signed in. The debug build, which the agent drives by command, still writes only
     * to the test account named in the bench config (`BuildConfig.WRITE_ACCOUNT`, read at build time from
     * outside the repo), as the bench does. Anything else is refused there before a request is sent.
     */
    private val writeGuard = com.questtube.youtube.actions.WriteGuard {
        if (BuildConfig.DEBUG && failNextWrite) {
            failNextWrite = false
            throw com.questtube.youtube.actions.WriteRefusedException("debug: simulated failure")
        }
        if (!BuildConfig.DEBUG) return@WriteGuard
        val allowed = BuildConfig.WRITE_ACCOUNT.removePrefix("@")
        val handle = auth.storedHandle()?.removePrefix("@")
        if (allowed.isEmpty() || handle == null || !handle.equals(allowed, ignoreCase = true)) {
            throw com.questtube.youtube.actions.WriteRefusedException("the debug build writes only to the test account")
        }
    }

    private val tvPlayerScript by lazy { com.questtube.youtube.history.TvPlayerScript(innerTube) }

    /** History reporting (P5-8), through the same write guard as the other writes. */
    private val historyReporter by lazy {
        com.questtube.youtube.history.TvHistoryReporter(innerTube, tvPlayerScript, writeGuard)
    }

    /**
     * P8-1: the signed-in TV `player` answer for the current video, read-only, fetched once before its first
     * start. It gives the projection, and history reporting reuses it instead of asking again.
     */
    private val tvPlayer by lazy { com.questtube.youtube.history.TvPlayer(innerTube, tvPlayerScript) }
    private var playerInfo: kotlinx.coroutines.Deferred<com.questtube.youtube.history.TvPlayer.Info?>? = null
    private var playerInfoFor: String? = null
    /** The current video's projection (P8-1). Flat until read, and when it cannot be read. */
    private val projection = androidx.compose.runtime.mutableStateOf(com.questtube.youtube.streams.VideoProjection.FLAT)

    private fun playerInfo(videoId: String): kotlinx.coroutines.Deferred<com.questtube.youtube.history.TvPlayer.Info?> {
        if (playerInfoFor == videoId) playerInfo?.let { return it }
        playerInfoFor = videoId
        return scope.async {
            try {
                kotlinx.coroutines.withTimeout(PLAYER_INFO_TIMEOUT_MS) { tvPlayer.fetch(videoId) }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                Log.w(QuestLog.tag("Playback"), "$videoId: TV player took over ${PLAYER_INFO_TIMEOUT_MS / 1000} s; playing flat")
                null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(QuestLog.tag("Playback"), "$videoId: TV player failed (${e.javaClass.simpleName}); playing flat")
                null
            }
        }.also { playerInfo = it }
    }
    private var historyJob: kotlinx.coroutines.Job? = null
    /** The playback being reported: its reports, and where and when the last span ended. */
    private class HistoryTrack(val videoId: String, val report: com.questtube.youtube.history.PlaybackReport, var fromMs: Long, var atMs: Long, var spans: Int = 0)
    private var historyTrack: HistoryTrack? = null
    private var historyStatus = "-"

    /** Your rating, subscription and Watch later state for the video playing, shown at once on a press. */
    private val engagement = androidx.compose.runtime.mutableStateOf(Engagement())
    private val engagementNotice = androidx.compose.runtime.mutableStateOf<String?>(null)
    /** The watched video's details and comments (P5-3), and the left panel's own state for it. */
    private val watchInfo = androidx.compose.runtime.mutableStateOf<WatchInfo?>(null)
    private val detailsList = androidx.compose.runtime.mutableStateOf(androidx.compose.foundation.lazy.LazyListState())
    private val descriptionExpanded = androidx.compose.runtime.mutableStateOf(false)
    /** The playlist being played through, if the video came from one (P5-4). */
    private val playQueue = androidx.compose.runtime.mutableStateOf<PlayQueue?>(null)
    private val upNextList = androidx.compose.runtime.mutableStateOf(androidx.compose.foundation.lazy.LazyListState())
    /** What is playing: the lookup's streams and the formats chosen from them (P5-5 quality menu). */
    private val started = androidx.compose.runtime.mutableStateOf<YouTubePlayback.Started?>(null)
    private val transportMenu = androidx.compose.runtime.mutableStateOf(false)
    private val speedSetting = androidx.compose.runtime.mutableStateOf(1f)
    /** Issue #52: Mono for the video playing now. Set from [monoVideos] when a video starts. */
    private val monoSetting = androidx.compose.runtime.mutableStateOf(false)
    private var watchJob: kotlinx.coroutines.Job? = null
    /**
     * Issue #37: percent of each video watched since the app started, by video ID. The lists on screen were
     * loaded before these videos were played, so YouTube's own figure on their tiles is behind; a tile shows
     * the larger of the two ([com.questtube.state.WatchProgress]). Dropped with the account's pages.
     */
    private val watchedHere = androidx.compose.runtime.mutableStateMapOf<String, Int>()

    /**
     * Where each video left in this run starts when played again, in ms (0: from the beginning), by video ID.
     * Newer than the start any tile on screen carries, which YouTube sent before the video was played here.
     */
    private val leftAtMs = HashMap<String, Long>()

    /** The tile last pressed: its resume point is where that video starts. */
    private var chosenTile: VideoItem? = null

    /**
     * Where [videoId] starts (the owner's word, 22 Dec 2026: "resume where the red line left off"): where this
     * run left it, else the start YouTube sent with its tile, the point the tile's red bar shows. A Short
     * always starts at its beginning. Returns the ms and where that came from, for the log.
     */
    private fun resumeFor(videoId: String): Pair<Long, String> {
        if (playQueue.value?.sourceKey == SHORTS_KEY) return 0L to "a Short"
        leftAtMs[videoId]?.let { return it to "where this run left it" }
        val tile = chosenTile?.takeIf { it.id == videoId }
            ?: playQueue.value?.let(::queueVideos)?.firstOrNull { it.id == videoId }
            ?: watchInfo.value?.related?.state?.value?.items?.firstOrNull { it.id == videoId }
            ?: pagers.values.firstNotNullOfOrNull { p -> p.state.value.items.firstOrNull { it.id == videoId } }
        val v = (tile as? VideoItem)?.takeIf { !it.isLive } ?: return 0L to "no tile"
        val ms = com.questtube.state.WatchProgress.tileResumeMs(v.resumeSeconds, v.watchedPercent, v.duration)
        return ms to when {
            v.resumeSeconds != null -> "YouTube's resume point"
            ms > 0 -> "the tile's ${v.watchedPercent}% bar of ${v.duration}"
            else -> "the tile has no resume point (bar ${v.watchedPercent?.let { "$it%" } ?: "none"})"
        }
    }

    /** A video is being left, with the player still on it: keep how far it got. */
    private fun noteWatched(videoId: String) {
        leftAtMs[videoId] = com.questtube.state.WatchProgress.resumeMs(playback.positionMs, playback.durationMs, playback.isLive)
        val percent = com.questtube.state.WatchProgress.percent(playback.positionMs, playback.durationMs, playback.isLive) ?: return
        val kept = com.questtube.state.WatchProgress.shown(watchedHere[videoId], percent) ?: return
        watchedHere[videoId] = kept
        Log.i(QuestLog.tag("Watch"), "$videoId left at $percent%, marked $kept% watched")
    }

    // Phase 10 (`planning/08-dlna.md`): media servers on the local network. Nothing here talks to YouTube.
    private val lanTag = QuestLog.tag("Lan")
    private val lan by lazy {
        val prefs = getSharedPreferences("lan", MODE_PRIVATE)
        com.questtube.lan.LanLibrary(
            scope,
            com.questtube.lan.DlnaSource(com.questtube.dlna.DlnaClient(log = { Log.i(lanTag, it) })),
            load = { prefs.getString("servers", null) },
            save = { prefs.edit().putString("servers", it).apply() },
            multicast = { search -> withMulticastLock(search) },
            log = { Log.i(lanTag, it) },
        )
    }
    /** The Network page's list position, and the text in its "add by address" box (hoisted for the debug `type`). */
    private val lanList = androidx.compose.foundation.lazy.LazyListState()
    private val lanAddress = androidx.compose.runtime.mutableStateOf("")
    /** What the player read from the file playing: its picture and sound, for the details panel. */
    private val lanTracks = androidx.compose.runtime.mutableStateOf<com.questtube.playback.FileTracks?>(null)
    /** The file you chose to play without its sound, which the headset cannot decode. Asked once per file. */
    private var lanSilentOk: String? = null

    /**
     * Android's Wi-Fi drops multicast packets unless an app holds this lock. The search's answers came
     * without it on the Quest 3 (P10-0), but it costs nothing and other networks may differ. Held for the
     * three seconds of a search and no longer.
     */
    private fun <T> withMulticastLock(search: () -> T): T {
        val wifi = applicationContext.getSystemService(WIFI_SERVICE) as android.net.wifi.WifiManager
        val lock = wifi.createMulticastLock("questtube-lan-scan").apply { setReferenceCounted(false); acquire() }
        return try { search() } finally { lock.release() }
    }

    /** One pager per feed page, kept while signed in so going back finds the page as it was (P4-6). */
    private val pagers = HashMap<String, FeedPager>()
    /** Each page's grid position, kept with its pager. */
    private val grids = HashMap<String, androidx.compose.foundation.lazy.grid.LazyGridState>()

    /** Channel headers, by channel id, filled in by the channel page's first request. */
    private val channelPages = androidx.compose.runtime.mutableStateMapOf<String, ChannelPage>()

    /** What a page shows on the grid: its key (for its pager and grid position), its title, and its pager. */
    private class PageSource(val key: String, val title: String?, val pager: FeedPager, val emptyText: String = "Nothing here yet.")

    /** Debug `fail-next`: the next page request fails, to show the error state. */
    @Volatile private var failNext = false

    private fun pager(key: String, keep: (FeedItem) -> Boolean, load: suspend (String?) -> FeedPage): FeedPager =
        pagers.getOrPut(key) {
            FeedPager(scope, key, { c ->
                if (BuildConfig.DEBUG && failNext) { failNext = false; throw java.io.IOException("debug: simulated failure") }
                load(c)
            }, keep, log = { Log.i(QuestLog.tag("Browse"), it) }, onError = ::onBrowseError)
        }

    /** A refused sign-in while browsing goes back to the sign-in screen; anything else stays on the page. */
    private fun onBrowseError(e: Exception) {
        if (e is com.questtube.youtube.auth.AuthException && e.tokenRejected) {
            Log.w(QuestLog.tag("Browse"), "sign-in refused while browsing, back to sign-in")
            runOnUiThread { store.dispatch(Intent.TokenRejected) }
        }
    }

    private fun library(feed: Feed, title: String, empty: String, keep: (FeedItem) -> Boolean = { it is VideoItem }) =
        PageSource(feed.name.lowercase(), title, pager(feed.name.lowercase(), keep) { c -> feeds.feed(feed, c) }, empty)

    /** Refresh: past the feed cache, from the top. */
    private fun refresh(src: PageSource) {
        if (!com.questtube.state.LanKeys.isLan(src.key)) feeds.invalidate()
        src.pager.refresh()
        scope.launch { gridFor(src.key).scrollToItem(0) }
    }

    /** The grid page for [page], or null for pages that are not grids (settings, search until P4-4). */
    private fun sourceFor(page: Page): PageSource? = when (page) {
        Page.Home -> library(Feed.HOME, "Home", "Your home feed is empty.")
        Page.Subscriptions -> library(Feed.SUBSCRIPTIONS, "Subscriptions", "No new videos from your subscriptions.")
        Page.WatchLater -> library(Feed.WATCH_LATER, "Watch later", "Nothing saved to Watch later.")
        Page.History -> library(Feed.HISTORY, "History", "Your history is empty.")
        Page.Liked -> library(Feed.LIKED, "Liked videos", "No liked videos yet.")
        Page.Playlists -> library(Feed.PLAYLISTS, "Playlists", "No playlists yet.") { it is PlaylistItem }
        Page.Channels -> library(Feed.CHANNELS, "Channels", "You aren't subscribed to any channels.") { it is ChannelItem }
        Page.Shorts -> PageSource(SHORTS_KEY, "Shorts", pager(SHORTS_KEY, { it is VideoItem }) { c -> feeds.shorts(c) }, "No Shorts right now.")
        is Page.Playlist -> "playlist:${page.id}".let { key ->
            // The playlist's own name comes with its first page.
            PageSource(key, null, pager(key, { it is VideoItem }) { c -> feeds.playlist(page.id, c) }, "This playlist is empty.")
        }
        is Page.Channel -> "channel:${page.id}".let { key ->
            PageSource(key, null, pager(key, { it is VideoItem }) { c ->
                if (c != null) feeds.channelShelf(c)
                else feeds.channel(page.id).let { ch ->
                    // The header is kept for the page; its uploads are the grid, continuing through the shelf.
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { channelPages[page.id] = ch }
                    FeedPage(ch.uploads?.items.orEmpty(), ch.uploads?.continuation)
                }
            })
        }
        // Phase 10: a folder on a media server. Its pages are asked of the server, never of YouTube.
        is Page.NetworkFolder -> PageSource(page.key, page.title, pager(page.key, { true }) { c -> lan.page(page, c) }, "No folders or videos here.")
        is Page.Search -> page.query.takeIf { it.isNotBlank() }?.let { q ->
            // The filters are part of the key (issue #36): each combination is its own list, loaded once and
            // found again as it was when a filter is switched back.
            "search:${page.filters.key}:$q".let { key ->
                PageSource(key, null, pager(key, { true }) { c -> feeds.search(q, c, page.filters) },
                    "No results for \u201c$q\u201d" + if (page.filters.isDefault) "." else " with these filters.")
            }
        }
        else -> null
    }

    /** The search bar's text, hoisted so the debug `type` command can type into it. */
    private val searchText = androidx.compose.runtime.mutableStateOf("")

    /**
     * The search filters last chosen (issue #36). A new search starts with them, so "VR180" set once holds
     * for the searches that follow; they are on show on the search page. Not saved: a fresh start of the app
     * searches everything again.
     */
    private var searchFilters = com.questtube.youtube.feeds.SearchFilters.NONE

    /** A filter was picked on the search page: the page on show is replaced, not stacked. */
    private fun refineSearch(page: Page.Search, filters: com.questtube.youtube.feeds.SearchFilters) {
        searchFilters = filters
        Log.i(QuestLog.tag("Browse"), "search filters ${filters.key}")
        store.dispatch(Intent.Refine(page.copy(filters = filters)))
    }

    /** A grid page: its pager started once, its own grid position, and a channel's header when it has one. */
    @androidx.compose.runtime.Composable
    private fun GridPage(page: Page, src: PageSource, searchFilterBar: (@androidx.compose.runtime.Composable () -> Unit)? = null) {
        // Everything inside the key, collector included. collectAsState keeps its last value for a frame when
        // its flow changes, so collected outside it, going back showed the old page's items in this page's grid
        // for one frame: the grid's position was clamped and a page loaded that nobody asked for (P4-6).
        androidx.compose.runtime.key(src.key) {
            val pager = src.pager
            val feed by pager.state.collectAsState()
            // A folder that failed while its server was off is asked for again when it is opened again: opening
            // it is asking. (A YouTube page that failed waits for Try again: AGENTS.md, be gentle with YouTube.)
            LaunchedEffect(pager) { if (page is Page.NetworkFolder && pager.state.value.pages == 0) pager.retry(); pager.start() }
            // Issue #25: arriving at Shorts from the left menu plays the run's first Short as soon as it loads.
            if (page == Page.Shorts) {
                val first = feed.items.firstOrNull()
                LaunchedEffect(first?.id) {
                    if (shortsAutoplay && first != null && pageOnShow() == Page.Shorts) {
                        shortsAutoplay = false
                        Log.i(QuestLog.tag("Browse"), "shorts: playing the run's first, ${first.id}")
                        select(first)
                    }
                }
            }
            val channel = (page as? Page.Channel)?.let { channelPages[it.id] }
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            FeedGrid(
                title = when (page) { is Page.Channel, is Page.Search -> null; else -> src.title ?: feed.title ?: "Playlist" },
                feed = feed,
                state = gridFor(src.key),
                onLoadMore = pager::loadMore,
                onRetry = pager::retry,
                onSelect = ::select,
                header = channel?.let { ch -> { ChannelHeader(ch, ::select) } } ?: searchFilterBar,
                onRefresh = if (page is Page.Search) null else ({ refresh(src) }),
                emptyText = src.emptyText,
                errorHelp = if (page is Page.NetworkFolder) "The media server didn't answer. Check that it is on, then try again." else "Check the headset's connection, then try again.",
                // A file on a media server has no Watch later, no playlists and nothing to hide (Phase 10).
                tileActions = if (page is Page.NetworkFolder) null else tileActions(src.key),
                notice = if (page is Page.NetworkFolder) null else playlistEdits.notice.value,
                watchedHere = { id -> watchedHere[id] },
                placeholder = if (page is Page.NetworkFolder) ({ item -> if (item is PlaylistItem) com.questtube.ui.QtIcons.Folder else com.questtube.ui.QtIcons.Film }) else ({ null }),
            )
            playlistEdits.dialog.value?.let { d ->
                PlaylistDialogView(d, onToggle = playlistEdits::toggle, onClose = { playlistEdits.closeDialog() })
            }
            tileFeedback.dialog.value?.let { d ->
                com.questtube.ui.HideDialogView(
                    d,
                    onNotInterested = { tileFeedback.send(com.questtube.browse.HideKind.NOT_INTERESTED) },
                    onChannel = { tileFeedback.askChannel(true) },
                    onConfirmChannel = { tileFeedback.send(com.questtube.browse.HideKind.CHANNEL) },
                    onGoBack = { tileFeedback.askChannel(false) },
                    onClose = { tileFeedback.close() },
                )
            }
            }
        }
    }

    /** Thumbnail buttons for a grid page. On Watch later itself, every loaded video is known to be saved. */
    private fun tileActions(key: String) = com.questtube.ui.TileActions(
        saved = { id -> playlistEdits.watchLater[id] ?: if (key == WATCH_LATER_KEY) true else null },
        busy = playlistEdits::busy,
        onWatchLater = { v ->
            if (key == WATCH_LATER_KEY && v.id !in playlistEdits.watchLater) playlistEdits.know(v.id, true)
            playlistEdits.toggleWatchLater(v.id)
        },
        onPlaylists = { v -> tileFeedback.close(); playlistEdits.openDialog(v.id, v.title) },
        onHide = { v -> playlistEdits.closeDialog(); tileFeedback.open(v) },
    )

    /**
     * A page from the left menu or the debug `goto`. Shorts starts a fresh run each time, and its page plays
     * the run's first Short as soon as it arrives (issue #25).
     */
    private fun navigate(page: Page) {
        if (page == Page.Shorts) {
            shortsAutoplay = true
            pagers[SHORTS_KEY]?.refresh()
        }
        if (page == Page.Home && homeAgain()) return
        store.dispatch(Intent.Navigate(page))
    }

    /**
     * Home asked for while Home is already on show (issue #49): back to the top of the feed, refreshed, as
     * the grid's own Refresh does. True when it was; false leaves the button to do what it always did.
     */
    private fun homeAgain(): Boolean {
        if (pageOnShow() != Page.Home) return false
        Log.i(QuestLog.tag("Browse"), "home again: top of the feed, refreshed")
        sourceFor(Page.Home)?.let(::refresh)
        return true
    }

    /** The top bar's Home: stops a playing video (issue #47); on Home already, refreshes it (issue #49). */
    private fun goHome() {
        if (store.state.value is AppState.Browsing) homeAgain()
        store.dispatch(Intent.GoHome)
    }

    /** Set by [navigate] to Shorts; the page's first loaded Short then plays, once. Back finds the grid. */
    private var shortsAutoplay = false

    private fun select(item: FeedItem) {
        if (com.questtube.state.LanKeys.isLan(item.id)) { selectLan(item.id); return }
        if (item is VideoItem) {
            chosenTile = item
            // Playlists, Watch later, Liked and Shorts play on in order; any other page starts no queue.
            val page = pageOnShow()
            val queued = page is Page.Playlist || page == Page.WatchLater || page == Page.Liked || page == Page.Shorts
            playQueue.value = if (queued) page?.let(::sourceFor)?.let { PlayQueue(it.key, it.pager.state.value.title ?: it.title, item.id) } else null
        }
        selectItem(item)
    }

    private fun selectItem(item: FeedItem) = store.dispatch(
        when (item) {
            // Picked on a page: over a video, that page becomes the way back (issue #47).
            is VideoItem -> Intent.SelectVideo(item.id, fromPage = true)
            is PlaylistItem -> Intent.Navigate(Page.Playlist(item.id))
            is ChannelItem -> Intent.SelectChannel(item.id)
        },
    )

    /**
     * A tile on a media server's folder page (Phase 10): a folder opens, a file plays, and the folder's other
     * files are what plays next, in the server's order.
     */
    private fun selectLan(key: String) {
        when (val entry = lan.entry(key)) {
            is com.questtube.lan.LanEntry.Folder -> store.dispatch(Intent.Navigate(entry.page))
            is com.questtube.lan.LanEntry.Video -> {
                val folder = pageOnShow() as? Page.NetworkFolder
                if (folder != null) playQueue.value = PlayQueue(folder.key, folder.title, key)
                store.dispatch(Intent.SelectLan(entry.video, fromPage = true))
            }
            null -> Log.w(lanTag, "$key is not on any folder page loaded")
        }
    }

    /** Playing [id]: a file's key plays the file; anything else is a YouTube video. */
    private fun playIntent(id: String): Intent =
        if (com.questtube.state.LanKeys.isLan(id)) lan.video(id)?.let { Intent.SelectLan(it) } ?: Intent.SelectVideo(id) else Intent.SelectVideo(id)

    /** True, with a warning in the log, for a file's key: the YouTube paths below turn it away (R43). */
    private fun notYouTube(id: String, what: String): Boolean {
        if (!com.questtube.state.LanKeys.isLan(id)) return false
        Log.w(lanTag, "$what was asked for a file's key and refused: nothing was sent to YouTube")
        return true
    }

    private fun gridFor(key: String) = grids.getOrPut(key) { androidx.compose.foundation.lazy.grid.LazyGridState() }
    private var testJob: kotlinx.coroutines.Job? = null
    private val store = AppStore()
    private var rig: ScreenRig? = null
    private var motion: ScreenMotionSystem? = null
    private var floor: GlowFloor? = null
    /** The backdrop behind the screen (`planning/07-environments.md`). */
    private var environment: com.questtube.scene.EnvironmentController? = null
    /** The flat screen's video surface, for coming back from the 360 sphere (P8-2). */
    private var flatSurface: android.view.Surface? = null
    private val immersive = com.questtube.scene.ImmersiveVideo { sphere ->
        (sphere ?: flatSurface)?.let { playback.setSurface(it) }
    }
    private var displayRate: com.questtube.display.DisplayRateSystem? = null
    private var controllerInput: ControllerInputSystem? = null
    private val curvedSetting = androidx.compose.runtime.mutableStateOf(false)
    /** Autoplay the next video (P4-7; used by the Up next panel in Phase 5). On by default, as on YouTube. */
    private val autoplaySetting = androidx.compose.runtime.mutableStateOf(true)
    /** Issue #26: the top bar shows whenever the progress bar does. Off by default (the old behaviour). */
    private val topWithTransportSetting = androidx.compose.runtime.mutableStateOf(false)
    /** Issue #45: the controllers and hands hide once left alone. On by default. Saved. */
    private val hideControllersSetting = androidx.compose.runtime.mutableStateOf(true)
    /** The floor's glow and reflection as Settings shows them, 0..1 of their ranges (P6-3). Saved. */
    private val floorGlowSetting = androidx.compose.runtime.mutableStateOf(GlowFloor.LIGHT / FLOOR_LIGHT_MAX)
    private val floorReflectionSetting = androidx.compose.runtime.mutableStateOf(GlowFloor.REFLECTION / FLOOR_REFLECTION_MAX)
    /** The floor's height and tilt (issue #19). Saved. */
    private val floorAdjustSetting = androidx.compose.runtime.mutableStateOf(com.questtube.scene.FloorAdjust())
    /** The environment chosen, by id, and how far a playing video dims its sky (Phase 9). Saved. */
    private val environmentSetting = androidx.compose.runtime.mutableStateOf(com.questtube.scene.EnvironmentCatalog.VOID)
    private val environmentDimSetting = androidx.compose.runtime.mutableStateOf(com.questtube.scene.EnvironmentController.DEFAULT_DIM)
    /** Issue #32: the screen's tilt from facing you, as Settings shows it. Saved with the screen's pose. */
    private val screenTiltSetting = androidx.compose.runtime.mutableStateOf(0f)
    /** Issue #56: Blend Mode and how far the picture's edges fade. Saved. */
    private val blendModeSetting = androidx.compose.runtime.mutableStateOf(com.questtube.scene.VideoBlend.DEFAULT_ON)
    private val blendAmountSetting = androidx.compose.runtime.mutableStateOf(com.questtube.scene.VideoBlend.DEFAULT_AMOUNT)
    private var blendTick = 0f
    private val confirmingSignOut = androidx.compose.runtime.mutableStateOf(false)

    /** The sleep timer (issue #29): its state, its dialog and the time in the dialog's box. */
    private val sleepTimer = androidx.compose.runtime.mutableStateOf(com.questtube.state.SleepTimer())
    private val sleepDialog = androidx.compose.runtime.mutableStateOf(false)
    private val sleepDraft = androidx.compose.runtime.mutableIntStateOf(com.questtube.state.SleepTimer.DEFAULT_MINUTES)
    private val sleepAlarm by lazy { com.questtube.playback.SleepAlarm(scope) }
    private var sleepJob: kotlinx.coroutines.Job? = null
    /** The alarm paused the video, so stopping the alarm starts it again. A video you paused yourself stays paused. */
    private var pausedForSleep = false

    /** The top bar's timer icon. Going off: stop the alarm and start again at the same length. Otherwise: the dialog. */
    private fun onSleepIcon(): String {
        val t = sleepTimer.value
        if (t.ringing) {
            stopRinging()
            sleepTimer.value = t.restart(SystemClock.elapsedRealtime())
            watchSleepTimer()
            val resume = pausedForSleep && store.state.value is AppState.Watching
            pausedForSleep = false
            if (resume) playback.resume()
            Log.i(QuestLog.tag("Sleep"), "alarm stopped at the icon; timer started again for ${t.lengthMs / 1000} s" + if (resume) ", video resumed" else "")
            return "alarm stopped, timer restarted"
        }
        if (sleepDialog.value) closeSleepDialog() else {
            sleepDraft.intValue = t.minutes
            sleepDialog.value = true
            Log.i(QuestLog.tag("Sleep"), "dialog opened, timer ${t.phase}")
        }
        return "sleep dialog open ${sleepDialog.value}"
    }

    private fun closeSleepDialog() {
        sleepDialog.value = false
        Log.i(QuestLog.tag("Sleep"), "dialog closed")
    }

    /** The dialog's Start: the time in the box, from now. Starts over if a timer was already counting down. */
    private fun startSleepTimer(minutes: Int, lengthMs: Long? = null) {
        stopRinging()
        pausedForSleep = false
        val now = SystemClock.elapsedRealtime()
        val t = if (lengthMs == null) sleepTimer.value.start(minutes, now) else sleepTimer.value.startFor(minutes, lengthMs, now)
        sleepTimer.value = t
        sleepDialog.value = false
        getSharedPreferences("settings", MODE_PRIVATE).edit().putInt("sleep_minutes", t.minutes).apply()
        watchSleepTimer()
        Log.i(QuestLog.tag("Sleep"), "timer started for ${t.lengthMs / 1000} s")
    }

    /** The dialog's Cancel, and signing out: no timer. */
    private fun cancelSleepTimer() {
        sleepJob?.cancel()
        stopRinging()
        pausedForSleep = false
        if (sleepTimer.value.phase != com.questtube.state.SleepTimer.Phase.OFF) Log.i(QuestLog.tag("Sleep"), "timer cancelled")
        sleepTimer.value = sleepTimer.value.cancel()
        sleepDialog.value = false
    }

    /** Looks at the running timer four times a second, and sets the alarm off when it reaches zero. */
    private fun watchSleepTimer() {
        sleepJob?.cancel()
        sleepJob = scope.launch {
            while (sleepTimer.value.running) {
                delay(250)
                settleSleepTimer(headsetOn)
            }
        }
    }

    /** Zero with the headset on: the alarm. Zero with it off: the timer turns itself off, and says nothing. */
    private fun settleSleepTimer(worn: Boolean) {
        val was = sleepTimer.value
        val t = was.tick(SystemClock.elapsedRealtime(), worn)
        if (t === was) return
        sleepTimer.value = t
        if (t.ringing) ring() else Log.i(QuestLog.tag("Sleep"), "timer ran out with the headset off: timer off, no alarm")
    }

    /** Zero: the video pauses, the room flashes, the alarm sounds, and the top bar shows its flashing icon. */
    private fun ring() {
        val playing = store.state.value is AppState.Watching && playback.playWhenReady
        if (playing) { playback.pause(); pausedForSleep = true }
        sleepDialog.value = false
        environment?.alarm = true
        // Behind another app or the system's menu it waits to sound until it is back in front (onResume).
        if (inFront) sleepAlarm.start()
        Log.i(QuestLog.tag("Sleep"), "timer reached zero: ${if (playing) "video paused at ${playback.positionMs} ms" else "nothing playing"}, alarm on")
    }

    private fun stopRinging() {
        environment?.alarm = false
        sleepAlarm.stop()
    }
    /** The screen's list, until Phase 4 brings real pages. Kept here so `list` can report its position. */
    private val screenList = androidx.compose.foundation.lazy.LazyListState()
    /** Debug: a bench command (`play`, `run-tests`) is playing outside the store's `Watching`. */
    @Volatile private var directPlayback = false
    /** Until this time (elapsed realtime), a seek made with the menus hidden shows the transport bar (P5-2). */
    @Volatile private var transportPeekUntil = 0L
    /** The trigger showed the bar with the menus hidden. Issue #60: it hides after 8 s with no click or hover. */
    @Volatile private var transportPinned = false
    private val transportIdle = com.questtube.input.TransportIdle()
    /** The pointer is on the transport bar or its open menu, so a trigger press there is a click, not a toggle. */
    @Volatile private var pointerOnTransport = false
    /** The pointer is on the top bar's icons: with issue #26's setting on, a trigger press there is a click too. */
    @Volatile private var pointerOnTop = false
    /** The video already resolved a second time after a 403 (R29). Reset when another video starts. */
    private var reResolved: String? = null
    /** The video that already fell back to a lower quality after a second 403 (R29), once per video. */
    private var fellBack: String? = null

    /**
     * R29: a resume waiting out YouTube's first-minute refusal. It starts at [atMs] (elapsed realtime) from
     * [targetMs]; stick seeks and the seek bar move the target while it waits (P7-5, your report of 18 Dec 2026).
     */
    private class Resuming(val atMs: Long, val durationMs: Long, startMs: Long) {
        val targetMs = androidx.compose.runtime.mutableLongStateOf(startMs)
    }
    private val resuming = androidx.compose.runtime.mutableStateOf<Resuming?>(null)
    /** Shown on the screen in place of the video when it stopped and won't go on by itself. */
    private val playbackProblem = androidx.compose.runtime.mutableStateOf<String?>(null)
    private var stoppedAtMs = 0L
    /** What Try again does on the problem page, and whether it offers Play next (P5-9). */
    private var problemRetry: () -> Unit = {}
    /** What the problem page's first button says: "Try again", or what else can be done (P10-6). */
    private val problemRetryLabel = androidx.compose.runtime.mutableStateOf<String?>("Try again")
    private var problemOffersNext = false
    private var networkAttempts = 0
    private var networkJob: kotlinx.coroutines.Job? = null
    private var videoStartedAt = 0L

    override fun registerFeatures(): List<SpatialFeature> {
        val features = mutableListOf<SpatialFeature>(VRFeature(this), ComposeFeature())
        features.addAll(DebugFeatures.create(this, spatial))
        return features
    }

    override fun registerPanels(): List<PanelRegistration> {
        // Thumbnails fade in as they arrive instead of snapping in (issue #12 follow-up).
        coil3.SingletonImageLoader.setSafe { ctx -> coil3.ImageLoader.Builder(ctx).crossfade(com.questtube.screen.PanelFade.IN_MS).build() }
        return listOf(
            screenRegistration(),
            videoRegistration(),
            immersive.registration(),
            leftRegistration(),
            rightRegistration(),
            topRegistration(),
            transportRegistration(),
        )
    }

    override fun onResume() {
        super.onResume()
        Log.i(QuestLog.tag("Lifecycle"), "activity resumed")
        if (BuildConfig.DEBUG) DebugCommands.handler = ::debugCommand
        inFront = true
        // An alarm still going off sounds again once the app is back in front.
        if (sleepTimer.value.ringing) sleepAlarm.start()
    }

    override fun onPause() {
        Log.i(QuestLog.tag("Lifecycle"), "activity paused")
        DebugCommands.handler = null
        inFront = false
        // The alarm's icon cannot be reached while the app is not in front, so it does not sound there.
        sleepAlarm.stop()
        super.onPause()
    }

    // P7-4: taking the headset off pauses a playing video; putting it back on resumes it, but only
    // when the pause was ours. A video you paused yourself stays paused.
    private var pausedForHeadset = false
    /** The headset is on a head. A sleep timer that runs out while it is not turns itself off (issue #29). */
    @Volatile private var headsetOn = true
    /** Between onResume and onPause. */
    private var inFront = false

    override fun onHMDUnmounted() {
        super.onHMDUnmounted()
        headsetOn = false
        val playing = store.state.value is AppState.Watching && playback.playWhenReady
        if (playing) { playback.pause(); pausedForHeadset = true }
        Log.i(QuestLog.tag("Lifecycle"), "headset off: ${if (playing) "paused at ${playback.positionMs} ms" else "nothing playing"}")
    }

    override fun onHMDMounted() {
        super.onHMDMounted()
        // A timer that ran out while the headset was off is settled as that, before it can go off now.
        settleSleepTimer(worn = false)
        headsetOn = true
        // If the sleep timer was going off when the headset came off, the video waits for its icon like any
        // video the alarm paused.
        val ringing = sleepTimer.value.ringing
        if (ringing && pausedForHeadset) pausedForSleep = true
        val resume = pausedForHeadset && !ringing && store.state.value is AppState.Watching
        pausedForHeadset = false
        if (resume) playback.resume()
        Log.i(QuestLog.tag("Lifecycle"), "headset on: ${if (resume) "resumed at ${playback.positionMs} ms" else "nothing to resume"}")
    }

    override fun onSessionStateChanged(state: com.meta.spatial.runtime.SessionState) {
        super.onSessionStateChanged(state)
        Log.i(QuestLog.tag("Lifecycle"), "session $state")
    }

    override fun onDestroy() {
        account.stop()
        sleepAlarm.stop()
        scope.cancel()
        playback.release()
        super.onDestroy()
    }

    override fun onSceneReady() {
        super.onSceneReady()
        if (sceneConfigured) return
        sceneConfigured = true

        scene.setReferenceSpace(ReferenceSpace.LOCAL_FLOOR)
        scene.enablePassthrough(false)
        // The floor draws its own colour (GlowFloor); this light is for anything else lit in the scene.
        scene.setLightingEnvironment(
            ambientColor = Vector3(0.03f, 0.03f, 0.035f),
            sunColor = Vector3(2.0f, 2.0f, 2.1f),
            sunDirection = -Vector3(1.0f, 3.0f, -2.0f),
            environmentIntensity = 0.05f,
        )

        // Thumbsticks stay free for later seek and screen distance.
        if (systemManager.tryFindSystem<LocomotionSystem>() != null) {
            systemManager.unregisterSystem<LocomotionSystem>()
        }

        val screenPrefs = getSharedPreferences("screen", MODE_PRIVATE)

        CodecProbe.logDecoders()
        CodecProbe.logLocalMediaDecoders()
        val glowFloor = GlowFloor(this).also { floor = it }
        // The screen rig: six panels hanging from one parent, shown by state (P3-2).
        ScreenRig.startCurved = screenPrefs.getBoolean("screen_curved", false)
        curvedSetting.value = ScreenRig.startCurved
        getSharedPreferences("settings", MODE_PRIVATE).let { p ->
            blendModeSetting.value = p.getBoolean(com.questtube.scene.VideoBlend.PREF_ON, com.questtube.scene.VideoBlend.DEFAULT_ON)
            blendAmountSetting.value = com.questtube.scene.VideoBlend.clampAmount(
                p.getFloat(com.questtube.scene.VideoBlend.PREF_AMOUNT, com.questtube.scene.VideoBlend.DEFAULT_AMOUNT),
            )
            ScreenRig.startBlend = blendModeSetting.value
        }
        autoplaySetting.value = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("autoplay", true)
        topWithTransportSetting.value = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("top_with_transport", false)
        hideControllersSetting.value = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("hide_controllers", true)
        monoVideos.size // load the list of videos that play in mono (issue #52)
        // Issue #29: the sleep timer's length last used. The timer itself does not outlive the app.
        sleepTimer.value = com.questtube.state.SleepTimer(
            com.questtube.state.SleepTimer.clamp(getSharedPreferences("settings", MODE_PRIVATE).getInt("sleep_minutes", com.questtube.state.SleepTimer.DEFAULT_MINUTES)),
        )
        getSharedPreferences("settings", MODE_PRIVATE).let { p ->
            setFloorGlow(p.getFloat("floor_glow", floorGlowSetting.value))
            setFloorReflection(p.getFloat("floor_reflection", floorReflectionSetting.value))
            floorAdjustSetting.value = com.questtube.scene.FloorAdjust(p.getFloat("floor_height", 0f), p.getFloat("floor_tilt", 0f)).clamped()
            glowFloor.adjust = floorAdjustSetting.value
        }
        // Phase 9: the environment saved last. One that is gone, or none, is the dark room.
        val env = com.questtube.scene.EnvironmentController(this, BuildConfig.DEBUG).also { environment = it }
        getSharedPreferences("settings", MODE_PRIVATE).let { p ->
            environmentSetting.value = env.select(p.getString("environment", null)).id
            environmentDimSetting.value = p.getFloat("environment_dim", environmentDimSetting.value).coerceIn(0f, 1f)
            env.dim = environmentDimSetting.value
        }
        systemManager.registerSystem(
            com.questtube.scene.EnvironmentSystem(env, floorTurn = { glowFloor.frame.quaternion() }) {
                // A video's picture is on the screen (the bench's direct playback counts).
                (store.state.value is AppState.Watching || directPlayback) && playback.firstFrameShown && playbackProblem.value == null
            },
        )
        val screen = ScreenRig.create().also { rig = it }
        setUiLayerZ(UI_Z_INDEX)
        // Issue #32: a grab and Recenter face the screen to your head, wherever it is.
        val motionSystem = ScreenMotionSystem(screen, screenPrefs, viewer = { scene.getViewerPose().t }).also { motion = it }
        screenTiltSetting.value = motionSystem.pose.tiltDegrees
        // Issue #31: the SDK's pointer stops 5 m out and the screen can be pushed to 8 m, where nothing could
        // then be pointed at or clicked. The pointer now reaches past the farthest the screen goes.
        setPointerReach(ScreenPlacement.POINTER_REACH_METERS)
        // Section 9: the floor glows while the picture is up.
        systemManager.registerSystem(
            GlowFloorSystem(
                glowFloor,
                video = { screen.panels.getValue(com.questtube.screen.PanelId.SCREEN_VIDEO) },
                page = { screen.panels.getValue(com.questtube.screen.PanelId.SCREEN_UI) },
                screen = screen.rig,
                fit = { screen.videoFit },
                viewer = { scene.getViewerPose() },
            ) {
                // The picture while it plays; otherwise the page on the screen (P6-4).
                if (store.state.value is AppState.Watching && playback.firstFrameShown && playbackProblem.value == null) GlowSource.VIDEO
                else GlowSource.PAGE
            },
        )
        systemManager.registerSystem(motionSystem)
        // Issue #56: the fade width, sent every frame so a slider drag shows at once.
        systemManager.registerSystem(object : com.meta.spatial.core.SystemBase() {
            override fun execute() { pushBlendShader() }
        })
        pushBlendShader()
        // Issue #60: trigger-opened bars hide after 8 s with no click or hover.
        systemManager.registerSystem(object : com.meta.spatial.core.SystemBase() {
            override fun execute() { tickTransportIdle() }
        })
        // P7-1: the display runs at a whole multiple of the playing video's frame rate.
        systemManager.registerSystem(
            com.questtube.display.DisplayRateSystem(
                scene,
                watching = { store.state.value is AppState.Watching },
                frameRate = { if (playback.firstFrameShown) playback.frameRate else null },
            ).also { displayRate = it },
        )
        systemManager.registerSystem(
            ControllerInputSystem(
                // Issue #47: with a page over the video the stick's sideways push seeks nothing, as when
                // browsing; A still plays and pauses the video behind the page.
                { i -> if (i is PlayerIntent.TogglePause || (store.state.value as? AppState.Watching)?.overlay == null) dispatch(i) },
                onDepth = { motionSystem.depth = it },
                onSideways = { motionSystem.sideways = it },
                onB = { e -> if (e == BButton.Event.HOLD) store.dispatch(Intent.HoldB) else back(Intent.PressB) },
                onGrip = { held, pose ->
                    val f = pose.forward()
                    motionSystem.grabInput(held, pose.t.x, pose.t.y, pose.t.z, f.x, f.y, f.z)
                },
                onTrigger = ::onTrigger,
                skipMode = { portraitVideo },
                onSkip = ::onSkip,
                hideWhenIdle = { hideControllersSetting.value },
            ).also { controllerInput = it },
        )
        // D6: the app decides what the stick does over a panel, so the SDK's own stick scrolling is off.
        scene.setPanelControllerScrollFactor(0f)
        systemManager.registerSystem(
            ScreenLayoutSystem(
                screen, store.state, { directPlayback }, { playback.firstFrameShown && playbackProblem.value == null },
                { showTransportAlone() }, { immersive.active }, { topWithTransportSetting.value },
                dialog = { sleepDialog.value }, alarm = { sleepTimer.value.ringing },
            ),
        )
        store.onTransition = ::onTransition
        account.start()
        playback.onError = ::onPlaybackError
        playback.onEnded = ::onVideoEnded
        playback.onTracks = ::onFileTracks
        // The video panel is rebuilt for a new shape on the curved screen: the player lets go of its surface
        // first, and takes the shape from the chosen stream before the decoder starts, so it seldom has to.
        screen.beforeVideoRebuild = { playback.detachSurface() }
        playback.onChosenSize = { w, h -> portraitVideo = h > w; screen.fitVideo(VideoFit.fit(w, h)) }
        playback.onVideoSize = { size ->
            portraitVideo = size.height > size.width
            val fit = VideoFit.fit(size.width, size.height, size.pixelWidthHeightRatio)
            screen.fitVideo(fit)
            Log.i(QuestLog.tag("Screen"), "video ${size.width}x${size.height}: quad scale ${"%.3f".format(fit.x)} x ${"%.3f".format(fit.y)}")
        }

        Log.i(QuestLog.tag("Scene"), "Dark room ready")
    }

    /**
     * Direct-to-surface video. Its pixel size follows the video, so the display option is only a
     * placeholder. It is a compositor layer at [VIDEO_Z_INDEX]; UI panels go above it.
     */
    /**
     * The picture on the readable path (D4, 03-architecture.md section 9), so the floor shader can sample
     * it. 4K panel pixels so 2160p is not scaled down; mips so the shader can read it blurred.
     */
    private fun videoRegistration(): PanelRegistration =
        com.questtube.scene.ReadableVideoPanelRegistration(
            R.id.video_panel,
            surfaceConsumer = { _, surface -> flatSurface = surface; if (!immersive.active) playback.setSurface(surface) },
            settingsCreator = {
                com.meta.spatial.toolkit.ReadableMediaPanelSettings(
                    shape = mediaScreenShape(),
                    display = PixelDisplayOptions(width = 3840, height = 2160),
                    rendering = com.meta.spatial.toolkit.ReadableMediaPanelRenderOptions(
                        mips = GLOW_MIPS,
                        zIndex = VIDEO_Z_INDEX,
                        // A compositor layer cannot run a pixel shader, so Blend Mode draws the
                        // picture as a mesh. Off, the sharp layer stays.
                        renderMode = if (com.questtube.screen.ScreenRig.buildBlend) {
                            com.meta.spatial.toolkit.PanelRenderMode.Mesh()
                        } else {
                            com.meta.spatial.toolkit.PanelRenderMode.Layer()
                        },
                    ),
                )
            },
            configure = {
                // Issue #56: the SDK's ReadableVideoSurfacePanelRegistration never runs config { },
                // so this registration writes the panel shader onto the mesh itself.
                if (com.questtube.screen.ScreenRig.buildBlend) {
                    panelShader = com.questtube.scene.VideoBlend.SHADER
                    forceSceneTexture = true
                    // 0.15.0 still creates a layer for Mesh(); drop it so the shader is what shows.
                    layerConfig = null
                    alphaMode = com.meta.spatial.runtime.AlphaMode.TRANSLUCENT
                    includeGlass = false
                    enableLayerFeatheredEdge = false
                }
            },
        )

    /** Side effects of a state change: start and stop playback. Logged under QuestTube/State. */
    private fun onTransition(from: AppState, intent: Intent, to: AppState) {
        Log.i(QuestLog.tag("State"), "${describe(from)} --${intent}--> ${describe(to)}")
        if (to is AppState.SignedOut && from !is AppState.SignedOut) {
            // Sign-out revokes; a refused token was already deleted; adding an account keeps this one (P7-0).
            account.afterSignOut(intent)
        }
        // Another account is next: drop what this one saw.
        if (to is AppState.SignedOut && from !is AppState.SignedOut) forgetAccountData()
        // Issue #29: the timer's dialog goes with the page it was opened over; signed out there is no timer,
        // since its icon is in the top bar, which the sign-in page does not have.
        if (to::class != from::class || pageOnShow(to) != pageOnShow(from)) sleepDialog.value = false
        if (to is AppState.SignedOut) cancelSleepTimer()
        // Settings or Account over a video: the stick scrolls the page wherever the pointer is, and never moves the screen.
        ListFocus.always = when ((to as? AppState.Watching)?.overlay) { Page.Settings -> "settings"; Page.Account -> "account"; else -> null }
        if ((to as? AppState.Watching)?.menusVisible != true) transportMenu.value = false
        if (!com.questtube.browse.PlaylistEdits.dialogStays(from, to)) { playlistEdits.closeDialog(); tileFeedback.close() }
        transportPinned = false
        transportIdle.closed()
        val wasVideo = (from as? AppState.Watching)?.videoId
        val nowVideo = (to as? AppState.Watching)?.videoId
        if (nowVideo != null && nowVideo != wasVideo && !trailMoving) watchTrail.chose(wasVideo)
        if (nowVideo == null) watchTrail.clear()
        // Issue #37: before anything below stops the player, which still holds the video being left.
        if (wasVideo != null && wasVideo != nowVideo && to !is AppState.SignedOut) noteWatched(wasVideo)
        if (nowVideo != null && nowVideo != wasVideo) {
            directPlayback = false
            reResolved = null
            fellBack = null
            resuming.value = null
            playbackProblem.value = null
            networkAttempts = 0
            networkJob?.cancel()
            videoStartedAt = SystemClock.elapsedRealtime()
            flushHistory()
            playerInfoFor = null
            projection.value = com.questtube.youtube.streams.VideoProjection.FLAT
            // Video to video (a skip, Up next, autoplay): the old one stops now and the spinner shows, instead of
            // it playing on for the several seconds the new one takes to resolve, which looks like nothing happened.
            if (wasVideo != null) playback.stop()
            lanTracks.value = null
            val file = (to as AppState.Watching).lan
            if (file != null) {
                // Phase 10: a file from a media server. No lookup, no details, no comments, no history report.
                startLan(file)
            } else {
                val (startMs, why) = resumeFor(nowVideo)
                Log.i(QuestLog.tag("Watch"), "$nowVideo starts at ${startMs / 1000} s: $why")
                startVideo(nowVideo, startMs, "$nowVideo watch")
                loadWatchInfo(nowVideo)
                trackHistory(nowVideo)
            }
        } else if (nowVideo == null && wasVideo != null) {
            lanTracks.value = null
            lanSilentOk = null
            showProjection(com.questtube.youtube.streams.VideoProjection.FLAT)
            testJob?.cancel()
            resuming.value = null
            playbackProblem.value = null
            playback.stop()
            watchJob?.cancel()
            watchInfo.value = null
            playQueue.value = null
            started.value = null
            flushHistory()
        }
    }

    /**
     * P5-8: once the first frame shows, report the playback (one `player` call and one ping), then every
     * [WatchSpans.TICK_MS] report the span just watched. Seeks and pauses report nothing. Any failure stops
     * reporting for this video; nothing is retried.
     */
    private fun trackHistory(videoId: String) {
        if (notYouTube(videoId, "history")) return
        historyJob?.cancel()
        historyTrack = null
        historyStatus = "waiting for the first frame"
        val tag = QuestLog.tag("History")
        historyJob = scope.launch {
            while (!playback.firstFrameShown) kotlinx.coroutines.delay(500)
            val info = playerInfo(videoId).await()
            if (info == null) {
                historyStatus = "not reported: no TV player answer"
                Log.w(tag, "$videoId: $historyStatus")
                return@launch
            }
            val report = try {
                historyReporter.start(info)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                historyStatus = "not reported: ${e.javaClass.simpleName}"
                Log.w(tag, "$videoId: $historyStatus (${e.message})")
                return@launch
            }
            if (report == null) {
                historyStatus = "not reported: no tracking URLs"
                Log.w(tag, "$videoId: $historyStatus")
                return@launch
            }
            val track = HistoryTrack(videoId, report, playback.positionMs, SystemClock.elapsedRealtime()).also { historyTrack = it }
            historyStatus = "playback reported"
            Log.i(tag, "$videoId: playback reported at ${track.fromMs / 1000} s")
            while (true) {
                kotlinx.coroutines.delay(WatchSpans.TICK_MS)
                if (!reportSpan(track)) return@launch
            }
        }
    }

    /** Reports the span since the last one, if playing explains it. False when reporting failed. */
    private suspend fun reportSpan(track: HistoryTrack): Boolean {
        val to = playback.positionMs
        val now = SystemClock.elapsedRealtime()
        val span = if (playback.paused) null else WatchSpans.span(track.fromMs, to, now - track.atMs, playback.speed)
        track.fromMs = to
        track.atMs = now
        if (span == null) return true
        return try {
            track.report.watched(span.fromSeconds, span.toSeconds)
            track.spans++
            historyStatus = "${track.spans} spans reported, last to ${span.toSeconds.toInt()} s"
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            historyStatus = "stopped: ${e.javaClass.simpleName}"
            Log.w(QuestLog.tag("History"), "${track.videoId}: $historyStatus")
            false
        }
    }

    /** Leaving a video: stop ticking and report the last few seconds watched, once. */
    private fun flushHistory() {
        historyJob?.cancel()
        historyJob = null
        val track = historyTrack ?: return
        historyTrack = null
        scope.launch { reportSpan(track); Log.i(QuestLog.tag("History"), "${track.videoId}: done, ${track.spans} spans") }
    }

    /**
     * A press on Like, Dislike, Subscribe or Save (P5-6): shown at once, then one write. On failure that field
     * goes back to what it was and the panel says so. Nothing is retried.
     */
    private fun press(w: Engagement.Write?) {
        w ?: return
        val videoId = (store.state.value as? AppState.Watching)?.videoId ?: return
        if (notYouTube(videoId, "a rating, subscription or save")) return
        val channelId = watchInfo.value?.takeIf { it.videoId == videoId }?.page?.details?.channelId
        if (w is Engagement.Write.Subscribe && channelId == null) return
        val before = engagement.value
        engagement.value = before.applying(w)
        engagementNotice.value = null
        val tag = QuestLog.tag("Actions")
        scope.launch {
            val still = { (store.state.value as? AppState.Watching)?.videoId == videoId }
            try {
                when (w) {
                    is Engagement.Write.Rate -> when (w.rating) {
                        Rating.LIKE -> actionsApi.like(videoId)
                        Rating.DISLIKE -> actionsApi.dislike(videoId)
                        Rating.INDIFFERENT -> actionsApi.removeLike(videoId)
                    }
                    is Engagement.Write.Subscribe -> if (w.on) actionsApi.subscribe(channelId!!) else actionsApi.unsubscribe(channelId!!)
                    is Engagement.Write.Save -> if (w.on) actionsApi.saveToWatchLater(videoId)
                        else actionsApi.removeFromWatchLater(videoId)
                }
                Log.i(tag, "$w done")
                if (w is Engagement.Write.Save) playlistEdits.wrote(videoId, w.on)
                if (still()) engagement.value = engagement.value.done(w)
                // The library pages it changes load fresh next time (not the playlist being played through).
                feeds.invalidate()
                val stale = when (w) {
                    is Engagement.Write.Rate -> "liked"
                    is Engagement.Write.Subscribe -> "subscriptions"
                    is Engagement.Write.Save -> null
                }
                if (w is Engagement.Write.Save) playlistChanged(com.questtube.youtube.actions.YouTubeActions.WATCH_LATER, videoId, w.on)
                else if (stale != null && playQueue.value?.sourceKey != stale) { pagers.remove(stale); grids.remove(stale) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(tag, "$w failed, rolled back: ${e.javaClass.simpleName}: ${e.message}")
                if (still()) {
                    engagement.value = engagement.value.rolledBack(w, before)
                    engagementNotice.value = when (w) {
                        is Engagement.Write.Rate -> "Couldn't change your rating."
                        is Engagement.Write.Subscribe -> "Couldn't change your subscription."
                        is Engagement.Write.Save -> "Couldn't change Watch later."
                    } + " Nothing changed."
                }
                onBrowseError(e)
            }
        }
    }

    /**
     * Issue #40: the bookmark on the card while watching. The same "Save to…" list as a thumbnail's playlist
     * button, for the video playing, shown over the card. One read for the playlists; each row one write.
     */
    private fun openWatchPlaylists(): String {
        val st = store.state.value as? AppState.Watching ?: return "not watching"
        if (notYouTube(st.videoId, "a playlist")) return "a file from a media server has no playlists"
        if (!st.menusVisible || st.overlay != null) return "menus are not up"
        tileFeedback.close()
        val title = watchInfo.value?.takeIf { it.videoId == st.videoId }?.page?.details?.title ?: ""
        playlistEdits.openDialog(st.videoId, title)
        Log.i(QuestLog.tag("Actions"), "${st.videoId}: playlist list opened while watching")
        return "playlist dialog opening for ${st.videoId}"
    }

    /** The quality menu's entries: every height the selector can play here, highest first, as "2160p60". */
    private fun qualityOptions(s: YouTubePlayback.Started?): List<QualityOption> {
        val streams = s?.streams?.takeIf { !it.isLive } ?: return emptyList()
        return com.questtube.youtube.streams.FormatSelector.qualities(streams, CodecProbe::accepts).map { h ->
            val fps = com.questtube.youtube.streams.FormatSelector.select(streams, h, CodecProbe::accepts)?.video?.fps ?: 30
            QualityOption(h, "${h}p" + if (fps > 30) "$fps" else "")
        }
    }

    /** Quality change (P5-5): same streams, a new cap, from where it was. No new lookup. */
    private fun setQuality(height: Int) {
        val s = started.value ?: return
        val w = store.state.value as? AppState.Watching ?: return
        val at = playback.positionMs
        Log.i(QuestLog.tag("Playback"), "quality ${height}p at ${at / 1000} s")
        started.value = youTubePlayback.start(s.streams, height, "${w.videoId} watch (${height}p)", at)
    }

    private fun setSpeed(speed: Float) {
        playback.setSpeed(speed)
        speedSetting.value = speed
    }

    /** Sets Mono from the list before the player starts, so the first sound is already right (issue #52). */
    private fun applyMonoFor(key: String) {
        val on = monoVideos.contains(key)
        monoSetting.value = on
        playback.setMono(on)
        Log.i(QuestLog.tag("Playback"), "$key starts ${if (on) "mono" else "normal"}")
    }

    /**
     * The Mono button and the debug command (issue #52). Writes the list for the video playing, then the
     * player. Heard a fraction of a second later: sound already handed to the device plays out first.
     */
    private fun setMono(on: Boolean) {
        val id = (store.state.value as? AppState.Watching)?.videoId
            ?: return
        monoVideos.set(id, on)
        monoSetting.value = on
        playback.setMono(on)
        Log.i(QuestLog.tag("Playback"), "$id mono ${if (on) "on" else "off"}")
    }

    /** YouTube: always. A file: only once its chosen sound track is known to be stereo. */
    private fun monoButtonShown(): Boolean {
        val w = store.state.value as? AppState.Watching ?: return false
        if (w.lan == null) return true
        return lanTracks.value?.sound?.channels == 2
    }

    /** The queue's videos in order, as loaded so far. */
    private fun queueVideos(q: PlayQueue): List<VideoItem> =
        pagers[q.sourceKey]?.state?.value?.items.orEmpty().filterIsInstance<VideoItem>()

    private fun playQueued(videoId: String) {
        playQueue.value = playQueue.value?.copy(videoId = videoId)
        playQueue.value?.let { q -> if (UpNext.queueNearEnd(queueVideos(q).map { it.id }, videoId)) pagers[q.sourceKey]?.loadMore() }
        store.dispatch(playIntent(videoId))
    }

    /** A related video leaves the playlist, as on YouTube. */
    private fun playRelated(videoId: String) {
        playQueue.value = null
        store.dispatch(playIntent(videoId))
    }

    /** Next: the playlist's next video, else the first related one. Returns what it chose, or null. */
    private fun playNext(reason: String): String? {
        val w = store.state.value as? AppState.Watching ?: return null
        val q = playQueue.value
        val queueIds = q?.let { queueVideos(it).map { v -> v.id } }
        val next = UpNext.next(queueIds, w.videoId, relatedIds(w.videoId)) ?: run {
            Log.i(QuestLog.tag("Watch"), "$reason: nothing up next"); return null
        }
        Log.i(QuestLog.tag("Watch"), "$reason: playing $next (${if (queueIds?.contains(next) == true) "playlist" else "related"})")
        if (queueIds?.contains(next) == true) playQueued(next) else playRelated(next)
        return next
    }

    /**
     * The related videos to follow [videoId]: its own, or, when it has none (it couldn't load, P5-9), those
     * of the video before it.
     */
    private fun relatedIds(videoId: String): List<String> =
        // A file has nothing related: after the folder's last file, nothing plays (and never a YouTube video).
        if (com.questtube.state.LanKeys.isLan(videoId)) emptyList()
        else watchInfo.value?.takeIf { it.videoId == videoId }?.related?.state?.value?.items.orEmpty().map { it.id }
            .ifEmpty { previousRelated }

    /** The related list of the last video whose details loaded, kept for [relatedIds]. */
    private var previousRelated: List<String> = emptyList()

    private fun hasNext(): Boolean {
        val w = store.state.value as? AppState.Watching ?: return false
        return UpNext.next(playQueue.value?.let { queueVideos(it).map { v -> v.id } }, w.videoId, relatedIds(w.videoId)) != null
    }

    /** Previous: the playlist's previous video, else back to the start of this one. */
    private fun playPrevious(): String? {
        val w = store.state.value as? AppState.Watching ?: return null
        val prev = UpNext.previous(playQueue.value?.let { queueVideos(it).map { v -> v.id } }, w.videoId)
        if (prev != null) playQueued(prev) else dispatch(PlayerIntent.SeekTo(0))
        return prev
    }

    /**
     * True while the video on the screen is taller than wide, which is what a Short is. Left and Right then
     * skip to Previous and Next instead of scrubbing, since Shorts are watched by skipping. It is only changed
     * when a new video's size arrives, so skipping on through the moments a new Short resolves keeps working.
     */
    @Volatile private var portraitVideo = false

    /** What the Shorts skip walked over: lets Previous go back to the Short before, and Next return. */
    private val watchTrail = WatchTrail()
    private var trailMoving = false
    private var lastSkipAt = 0L

    /** One push of the stick on a Short: [direction] is -1 for Previous, +1 for Next. Never repeats while held. */
    private fun onSkip(direction: Int): String {
        val w = store.state.value as? AppState.Watching ?: return "not watching"
        // Issue #47: a page over the video takes the stick as browsing does; nothing skips blind behind it.
        if (w.overlay != null) return "a page is over the video"
        val now = SystemClock.elapsedRealtime()
        if (now - lastSkipAt < SKIP_GUARD_MS) return "too soon"
        lastSkipAt = now
        val ids = playQueue.value?.let { queueVideos(it).map { v -> v.id } }
        fun go(id: String) {
            trailMoving = true
            try { if (ids?.contains(id) == true) playQueued(id) else playRelated(id) } finally { trailMoving = false }
        }
        return if (direction < 0) {
            val back = watchTrail.back(w.videoId)
            when {
                back != null -> { go(back); "previous: $back (trail)" }
                else -> playPrevious()?.let { "previous: $it (playlist)" } ?: "restarted"
            }
        } else {
            val forward = watchTrail.forward(w.videoId)
            if (forward != null) { go(forward); "next: $forward (trail)" }
            else playNext("skip")?.let { "next: $it" } ?: "nothing up next"
        }.also { Log.i(QuestLog.tag("Watch"), "stick skip $direction: $it") }
    }

    private fun onVideoEnded() {
        if (store.state.value !is AppState.Watching) return
        if (autoplaySetting.value) playNext("video ended") else Log.i(QuestLog.tag("Watch"), "video ended, autoplay off")
    }

    /** The right panel (P5-4): Up next while watching, nothing otherwise. */
    private fun rightRegistration(): ComposeViewPanelRegistration {
        val size = ScreenLayout.size(PanelId.RIGHT)
        return ComposeViewPanelRegistration(
            registrationId = ScreenRig.registrationId(PanelId.RIGHT),
            composeViewCreator = { _, context ->
                ComposeView(context).apply {
                    setFadingContent(PanelId.RIGHT) {
                        val s by store.state.collectAsState()
                        // Leaving a video, the panel fades out: it keeps the last video's list on show meanwhile.
                        val held = androidx.compose.runtime.remember { arrayOfNulls<AppState.Watching>(1) }
                        (s as? AppState.Watching)?.let { held[0] = it }
                        val st = (s as? AppState.Watching) ?: held[0]?.copy(menusVisible = false)
                        if (st == null) PanelPlaceholder("") else {
                            val info = watchInfo.value?.takeIf { it.videoId == st.videoId }
                            val related = info?.related?.state?.collectAsState()?.value
                            val q = playQueue.value
                            val queueItems = q?.let { pagers[it.sourceKey]?.state?.collectAsState()?.value?.items }
                            val file = st.lan != null
                            UpNextPanel(
                                // A folder's "3 of 547" counts the whole folder, not only the pages loaded so far.
                                queue = q?.let { QueueView(it.title ?: if (file) "Folder" else null, queueItems.orEmpty().filterIsInstance<VideoItem>(), st.videoId, total = if (file) lan.videoCount(it.sourceKey) else null) },
                                related = related,
                                active = st.menusVisible,
                                autoplay = autoplaySetting.value,
                                listState = upNextList.value,
                                onAutoplay = ::setAutoplay,
                                onQueued = ::playQueued,
                                onRelated = ::playRelated,
                                // A file's list is its folder, which pages as the list nears its end (Phase 10).
                                onLoadMore = { if (file) q?.let { pagers[it.sourceKey]?.loadMore() } else info?.related?.loadMore() },
                                onRetry = { info?.related?.retry() },
                                watchedHere = { id -> watchedHere[id] },
                                showRelated = !file,
                                detailsFailed = info?.error != null,
                                onRetryDetails = { loadWatchInfo(st.videoId) },
                            )
                        }
                    }
                }
            },
            settingsCreator = {
                UIPanelSettings(
                    shape = QuadShapeOptions(width = size.width, height = size.height),
                    display = DpPerMeterDisplayOptions(),
                    style = PanelStyleOptions(), // transparent, so the card's rounded corners show (issue #12)
                )
            },
        )
    }

    /** One `next` request for the video's details; comments wait until the left panel shows (P5-3). */
    private fun loadWatchInfo(videoId: String) {
        if (notYouTube(videoId, "details")) return
        watchJob?.cancel()
        watchInfo.value?.related?.state?.value?.items?.map { it.id }?.takeIf { it.isNotEmpty() }?.let { previousRelated = it }
        watchInfo.value = WatchInfo(videoId)
        detailsList.value = androidx.compose.foundation.lazy.LazyListState()
        upNextList.value = androidx.compose.foundation.lazy.LazyListState()
        engagement.value = Engagement()
        engagementNotice.value = null
        descriptionExpanded.value = false
        val tag = QuestLog.tag("Watch")
        watchJob = scope.launch {
            try {
                val page = watchApi.watch(videoId)
                val comments = (page.comments as? com.questtube.youtube.watch.CommentsState.Available)?.let {
                    CommentPager(scope, it.firstPage, { t -> watchApi.comments(t) }, log = { line -> Log.i(tag, line) })
                }
                // The first page came with the details: no request for it.
                val related = FeedPager(scope, "related", { c -> if (c == null) page.related else watchApi.moreRelated(c) },
                    keep = { it is VideoItem }, log = { line -> Log.i(tag, line) }, onError = ::onBrowseError).also { it.start() }
                watchInfo.value = WatchInfo(videoId, page, comments = comments, related = related)
                // Saved is known only when Watch later has been loaded and holds the video.
                val saved = playlistEdits.watchLater[videoId]
                    ?: pagers[WATCH_LATER_KEY]?.state?.value?.items?.any { it.id == videoId }?.takeIf { it }
                engagement.value = Engagement(rating = page.details.rating, subscribed = page.details.subscribed, saved = saved)
                Log.i(tag, "details loaded: comments ${if (comments != null) "on" else "off"}, related ${page.related.items.size}")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(tag, "details failed: ${e.javaClass.simpleName}" + ((e as? com.questtube.youtube.auth.AuthException)?.message?.let { " ($it)" } ?: ""))
                watchInfo.value = WatchInfo(videoId, error = e.message ?: e.javaClass.simpleName)
                onBrowseError(e)
            }
        }
    }

    /**
     * Phase 10 (P10-4): plays a file from a media server, from [startMs]. The file's address goes straight
     * to the player. Everything a YouTube video brings with it is cleared: its details, its related list,
     * your rating. The log gets the kind of file and its size, never its name or address.
     */
    private fun startLan(file: com.questtube.state.LanVideo, startMs: Long = 0) {
        testJob?.cancel()
        watchJob?.cancel()
        started.value = null
        watchInfo.value = null
        previousRelated = emptyList()
        engagement.value = Engagement()
        engagementNotice.value = null
        resuming.value = null
        upNextList.value = androidx.compose.foundation.lazy.LazyListState()
        historyStatus = "not reported: a file from a media server"
        showProjection(com.questtube.youtube.streams.VideoProjection.FLAT)
        val label = "lan ${file.mime ?: "video"}" + (file.sizeBytes?.let { " " + com.questtube.lan.LanTiles.size(it) } ?: "")
        Log.i(lanTag, "playing ${file.key} from ${startMs / 1000} s: $label, picture size ${if (file.width != null && file.height != null) "given by the server" else "to be read from the file"}")
        applyMonoFor(file.key)
        playback.playFile(file.url, "${file.key} $label", file.width, file.height, startMs)
    }

    /**
     * P10-6: what the player read from a file before decoding anything. A picture the headset cannot decode
     * stops it with the reason. Sound it cannot decode stops it once, to ask: it can play silent.
     */
    private fun onFileTracks(tracks: com.questtube.playback.FileTracks) {
        val file = (store.state.value as? AppState.Watching)?.lan ?: return
        lanTracks.value = tracks
        Log.i(lanTag, "${file.key}: picture ${tracks.pictureLine() ?: "none"}; sound ${tracks.soundLine() ?: "none"}" +
            (if (tracks.pictureCantPlay) "; picture NOT playable" else "") + if (tracks.soundCantPlay) "; sound NOT playable" else "")
        val cant = tracks.cantPlayReason()
        val silent = tracks.silentReason()
        if (cant != null) {
            playback.stop()
            // The headset will not grow a decoder: no "Try again", only the folder's next file if there is one.
            showProblem(cant, offerNext = true, retryLabel = null) { startLan(file) }
        } else if (silent != null && lanSilentOk != file.key) {
            playback.stop()
            showProblem("$silent It can play without sound.", offerNext = true, retryLabel = "Play without sound") { lanSilentOk = file.key; startLan(file) }
        }
    }

    /** P10-6: a file stopped. A server that stopped answering is tried again a few times; nothing else is. */
    private fun onFileError(file: com.questtube.state.LanVideo, f: PlaybackController.Failure) {
        stoppedAtMs = f.positionMs
        if (f.httpCode == null && f.network) {
            val wait = Failures.networkRetryDelay(networkAttempts)
            if (wait == null) {
                Log.w(lanTag, "${file.key}: the server still isn't answering after $networkAttempts tries: Try again offered")
                showProblem(Failures.SERVER_SILENT, offerNext = false) { networkAttempts = 0; retryConnection(file.key) }
            } else {
                networkAttempts++
                Log.i(lanTag, "${file.key}: the server stopped answering at ${f.positionMs / 1000} s: try $networkAttempts in ${wait / 1000} s")
                showProblem(Failures.CONNECTION_LOST, offerNext = false) { retryConnection(file.key) }
                networkJob?.cancel()
                networkJob = scope.launch { kotlinx.coroutines.delay(wait); retryConnection(file.key) }
            }
            return
        }
        Log.w(lanTag, "${file.key}: stopped at ${f.positionMs / 1000} s, ${f.httpCode?.let { "HTTP $it" } ?: f.codeName}")
        playback.stop()
        val at = f.positionMs
        showProblem(Failures.file(f.httpCode, f.codeName), offerNext = true) { startLan(file, at) }
    }

    private fun startVideo(videoId: String, startMs: Long, label: String, delayMs: Long = 0, startAt: () -> Long = { startMs }) {
        if (notYouTube(videoId, "a stream lookup")) return
        testJob?.cancel()
        started.value = null
        testJob = scope.launch {
            if (delayMs > 0) kotlinx.coroutines.delay(delayMs)
            val at = startAt()
            if (resuming.value != null) Log.i(QuestLog.tag("Playback"), "resuming $videoId at ${at / 1000} s")
            resuming.value = null
            val info = playerInfo(videoId).await()
            projection.value = info?.projection ?: com.questtube.youtube.streams.VideoProjection.FLAT
            Log.i(QuestLog.tag("Playback"), "$videoId: projection ${projection.value}")
            showProjection(projection.value)
            applyMonoFor(videoId)
            started.value = youTubePlayback.play(videoId, null, label, at) { reason ->
                showProblem(reason, offerNext = true, retry = ::retryVideo)
            }
        }
    }

    /** Sets the layer order of every UI panel on the rig (all but the flat video), as each panel's layer is ready. */
    private fun setUiLayerZ(z: Int) {
        val r = rig ?: return
        val objects = systemManager.findSystem<com.meta.spatial.toolkit.SceneObjectSystem>()
        for ((id, entity) in r.panels) {
            if (id == com.questtube.screen.PanelId.SCREEN_VIDEO) continue
            objects.getSceneObject(entity)?.thenAccept { so ->
                val layer = (so as? com.meta.spatial.runtime.PanelSceneObject)?.layer
                Log.i(QuestLog.tag("Immersive"), "$id layer ${if (layer != null) "z $z" else "none"}")
                layer?.setZIndex(z)
            }
        }
    }

    /**
     * PLY-10: a VR180 video goes on the 180 shape around the head, its front where the screen is, and the
     * floor goes; anything else uses the flat screen and brings the floor back.
     */
    private fun showProjection(p: com.questtube.youtube.streams.VideoProjection) {
        val head = scene.getViewerPose().t
        val yaw = com.questtube.screen.ScreenRig.YAW_SIGN * (motion?.pose?.yawDegrees ?: 0f)
        immersive.show(p, head, yaw)
        floor?.visible = !immersive.active
        environment?.hidden = immersive.active
    }

    /**
     * R29: "Try now" on the waiting page (the owner's word, 22 Dec 2026: "add a button to the timeout
     * countdown page to initiate a retry immediately"). The one fresh lookup the wait was for, made now, at
     * the place it was to resume. Only on the press: nothing asks again by itself. Returns what it did.
     */
    private fun resumeNow(): String {
        val r = resuming.value ?: return "not waiting"
        val videoId = (store.state.value as? AppState.Watching)?.videoId ?: return "not watching"
        if (SystemClock.elapsedRealtime() >= r.atMs) return "already resuming"
        Log.i(QuestLog.tag("Playback"), "Try now pressed ${(r.atMs - SystemClock.elapsedRealtime()) / 1000} s before the wait's end")
        startVideo(videoId, r.targetMs.longValue, "$videoId watch (resumed now)")
        return "resuming $videoId at ${r.targetMs.longValue / 1000} s now"
    }

    /** The loading page's line while a resume waits (R29): where it resumes, and in how many seconds. */
    @androidx.compose.runtime.Composable
    private fun resumingNote(r: Resuming): String {
        val now by androidx.compose.runtime.produceState(SystemClock.elapsedRealtime(), r) {
            while (true) { value = SystemClock.elapsedRealtime(); kotlinx.coroutines.delay(250) }
        }
        val left = ((r.atMs - now + 999) / 1000).coerceAtLeast(0)
        val at = com.questtube.ui.TransportTime.label(r.targetMs.longValue, r.durationMs)
        return if (left > 0) "YouTube needs a moment. Resuming at $at in $left s." else "Resuming at $at…"
    }

    /** P5-9: the screen shows [reason] in place of the video, with Try again and, if [offerNext], Play next. */
    private fun showProblem(reason: String, offerNext: Boolean, retryLabel: String? = "Try again", retry: () -> Unit) {
        Log.w(QuestLog.tag("Playback"), "showing: $reason")
        problemRetryLabel.value = retryLabel
        problemRetry = retry
        problemOffersNext = offerNext
        playbackProblem.value = reason
    }

    /**
     * R29 (your choice, 17 Dec 2026): YouTube refuses a used URL with 403 after an early forward seek, and a
     * later fresh resolve serves the same bytes. So a 403 mid-video resolves once more, no sooner than
     * [Recovery.delayMs] allows, and resumes where it stopped, once per video. A second refusal falls back once to a lower quality from the same lookup ([fallBack]); after that it stops with a message and Try again. Nothing else asks again by itself.
     */
    private fun onPlaybackError(f: PlaybackController.Failure) {
        val watching = store.state.value as? AppState.Watching ?: return
        // Phase 10: a file from a media server has its own, shorter, way of failing. No YouTube recovery.
        watching.lan?.let { onFileError(it, f); return }
        val videoId = watching.videoId
        val positionMs = f.positionMs
        stoppedAtMs = positionMs
        val tag = QuestLog.tag("Playback")
        if (f.httpCode == null) {
            if (f.network) {
                // P5-9: a dropped connection. The same media is prepared again after a wait, a few times.
                val wait = Failures.networkRetryDelay(networkAttempts)
                if (wait == null) {
                    Log.w(tag, "connection still lost after ${networkAttempts} tries: Try again offered")
                    showProblem(Failures.COULDNT_CONTINUE, offerNext = false) { networkAttempts = 0; retryConnection(videoId) }
                } else {
                    networkAttempts++
                    Log.i(tag, "connection lost at ${positionMs / 1000} s: try $networkAttempts in ${wait / 1000} s")
                    showProblem(Failures.CONNECTION_LOST, offerNext = false) { retryConnection(videoId) }
                    networkJob?.cancel()
                    networkJob = scope.launch { kotlinx.coroutines.delay(wait); retryConnection(videoId) }
                }
            } else {
                Log.w(tag, "player error ${f.codeName} at ${positionMs / 1000} s")
                playback.stop()
                showProblem(Failures.CANT_PLAY, offerNext = true, retry = ::retryVideo)
            }
            return
        }
        val code = f.httpCode
        if (code == 403 && reResolved != videoId) {
            reResolved = videoId
            val wait = Recovery.delayMs(videoStartedAt, SystemClock.elapsedRealtime())
            Log.i(QuestLog.tag("Playback"), "403 at ${positionMs / 1000} s: resolving once more in ${wait / 1000} s and resuming there")
            // Stopping shows the loading page instead of the frozen frame while it waits and looks up.
            // Seeks during the wait move where it resumes (see [dispatch]).
            val r = Resuming(SystemClock.elapsedRealtime() + wait, playback.durationMs, positionMs)
            resuming.value = r
            playback.stop()
            startVideo(videoId, positionMs, "$videoId watch (resumed)", wait) { r.targetMs.longValue }
        } else if (code == 403 && fellBack != videoId && fallBack(videoId, f)) {
            return
        } else {
            Log.w(QuestLog.tag("Playback"), "HTTP $code at ${positionMs / 1000} s: stopped, Try again offered")
            playback.stop()
            showProblem(Failures.COULDNT_CONTINUE, offerNext = true, retry = ::retryVideo)
        }
    }

    /**
     * R29, after the fresh lookup is refused too: the next lower quality, another format, from the same
     * lookup's URLs, so nothing new is asked of YouTube but the stream itself. Once per video. False when
     * there is nothing to fall to.
     */
    private fun fallBack(videoId: String, f: PlaybackController.Failure): Boolean {
        val s = started.value ?: return false
        val video = s.selection?.video ?: return false
        val qualities = com.questtube.youtube.streams.FormatSelector.qualities(s.streams, CodecProbe::accepts)
        val height = Recovery.fallbackHeight(qualities, video.height, video.itag, f.itag) ?: return false
        fellBack = videoId
        Log.i(QuestLog.tag("Playback"), "403 again on itag ${f.itag ?: "?"} at ${f.positionMs / 1000} s: falling back to ${height}p")
        playback.stop()
        started.value = youTubePlayback.start(s.streams, height, "$videoId watch (${height}p fallback)", f.positionMs)
        return started.value != null
    }

    /** The same media again, from where it stopped. After a minute of playing, the tries start over. */
    private fun retryConnection(videoId: String) {
        networkJob?.cancel()
        if ((store.state.value as? AppState.Watching)?.videoId != videoId) return
        playbackProblem.value = null
        playback.retry()
        networkJob = scope.launch {
            kotlinx.coroutines.delay(60_000)
            if (playbackProblem.value == null && playback.firstFrameShown) networkAttempts = 0
        }
    }

    /** Play next from the problem page: the playlist's next, else the first related video. */
    private fun playNextAfterProblem() {
        playbackProblem.value = null
        playNext("can't play")
    }

    /** Try again on the problem page: your own action, so it may resolve again. */
    private fun retryVideo() {
        val watching = store.state.value as? AppState.Watching ?: return
        val videoId = watching.videoId
        playbackProblem.value = null
        watching.lan?.let { startLan(it, stoppedAtMs); return }
        startVideo(videoId, stoppedAtMs, "$videoId watch (try again)")
    }

    /** Quad, or the cylinder when the curved setting is on (`03-architecture.md` 6.5). */
    /** The curved screen. The video's cylinder takes the video's shape (`ScreenRig.fitVideo`); the page's is the whole box. */
    private fun cylinder(fit: com.questtube.screen.VideoFit.Fit = com.questtube.screen.VideoFit.Fit(1f, 1f)) =
        CylinderShapeOptions(radius = ScreenLayout.CURVE_RADIUS, width = ScreenPlacement.WIDTH_METERS * fit.x, height = ScreenPlacement.HEIGHT_METERS * fit.y)

    private fun quad() = QuadShapeOptions(width = ScreenPlacement.WIDTH_METERS, height = ScreenPlacement.HEIGHT_METERS)

    private fun uiScreenShape(): com.meta.spatial.toolkit.UIPanelShapeOptions = if (ScreenRig.buildCurved) cylinder() else quad()

    private fun mediaScreenShape(): com.meta.spatial.toolkit.MediaPanelShapeOptions = if (ScreenRig.buildCurved) cylinder(ScreenRig.buildFit) else quad()

    private var doctorJob: kotlinx.coroutines.Job? = null

    /**
     * Debug `doctor` (P3-10): the bench's read-only checks, run here on the headset, one log line each
     * under QuestTube/Doctor. One run at a time, so it never sends a burst.
     */
    /** The diagnostics page's state (P7-2). */
    private val resolverHealth = androidx.compose.runtime.mutableStateOf<List<com.questtube.ui.ResolverLine>>(emptyList())
    private val diagnosticsLines = androidx.compose.runtime.mutableStateListOf<com.questtube.ui.CheckLine>()
    private val diagnosticsRunning = androidx.compose.runtime.mutableStateOf(false)
    private val diagnosticsSummary = androidx.compose.runtime.mutableStateOf<String?>(null)

    private fun refreshResolverHealth() {
        val now = System.currentTimeMillis()
        fun ago(t: Long) = ((now - t) / 60_000).let { if (it < 1) "just now" else "$it min ago" }
        fun inMin(t: Long) = ((t - now) / 60_000 + 1).let { "$it min" }
        resolverHealth.value = resolver.health().map { h ->
            val state = when {
                h.pausedUntilMs != null -> "paused after a bot check, for ${inMin(h.pausedUntilMs!!)}"
                h.demotedUntilMs != null -> "tried last for ${inMin(h.demotedUntilMs!!)}, after failing where another worked"
                h.lastFailureMs != null && (h.lastOkMs ?: 0) < h.lastFailureMs!! -> "last failed ${ago(h.lastFailureMs!!)} (${h.lastFailure})"
                h.lastOkMs != null -> "working, last used ${ago(h.lastOkMs!!)}"
                else -> "not used yet"
            }
            com.questtube.ui.ResolverLine(h.name, state, h.pausedUntilMs == null && h.demotedUntilMs == null && !state.startsWith("last failed"))
        }
    }

    /** The diagnostics page's button: the doctor's checks, shown as they finish. Once at a time. */
    private fun runDiagnostics() {
        if (diagnosticsRunning.value || doctorJob?.isActive == true) return
        diagnosticsRunning.value = true
        diagnosticsLines.clear()
        diagnosticsSummary.value = null
        val tag = QuestLog.tag("Doctor")
        doctorJob = scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            Log.i(tag, "diagnostics page: checks started")
            val failed = try {
                com.questtube.youtube.diagnostics.Doctor(auth, innerTube).run { line ->
                    if (line.pass) Log.i(tag, line.toString()) else Log.w(tag, line.toString())
                    scope.launch { diagnosticsLines += com.questtube.ui.CheckLine(line.name, line.pass, line.detail) }
                }
            } finally {
                scope.launch { diagnosticsRunning.value = false }
            }
            Log.i(tag, "-- ${if (failed == 0) "all lines pass" else "$failed failed"}")
            scope.launch { diagnosticsSummary.value = if (failed == 0) "All checks pass." else "$failed check${if (failed == 1) "" else "s"} failed." }
        }
    }

    private fun runDoctor(): String {
        if (doctorJob?.isActive == true) return "doctor already running"
        val tag = QuestLog.tag("Doctor")
        doctorJob = scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            Log.i(tag, "doctor started")
            val failed = com.questtube.youtube.diagnostics.Doctor(auth, innerTube).run { line ->
                if (line.pass) Log.i(tag, line.toString()) else Log.w(tag, line.toString())
            }
            Log.i(tag, "-- ${if (failed == 0) "all lines pass" else "$failed failed"}")
        }
        return "doctor started; lines go to QuestTube/Doctor"
    }

    private fun setFloorGlow(level: Float) {
        floorGlowSetting.value = level.coerceIn(0f, 1f)
        floor?.light = floorGlowSetting.value * FLOOR_LIGHT_MAX
    }

    private fun setFloorReflection(level: Float) {
        floorReflectionSetting.value = level.coerceIn(0f, 1f)
        floor?.reflection = floorReflectionSetting.value * FLOOR_REFLECTION_MAX
    }

    /** Issue #19: the floor's height and tilt. Applied at once and saved with each press. */
    private fun setFloorAdjust(a: com.questtube.scene.FloorAdjust) {
        val v = a.clamped()
        floorAdjustSetting.value = v
        floor?.adjust = v
        getSharedPreferences("settings", MODE_PRIVATE).edit()
            .putFloat("floor_height", v.heightMeters).putFloat("floor_tilt", v.tiltDegrees).apply()
        Log.i(QuestLog.tag("Settings"), "floor height ${v.heightLabel}, tilt ${v.tiltLabel}")
    }

    private fun saveFloorSettings() {
        getSharedPreferences("settings", MODE_PRIVATE).edit()
            .putFloat("floor_glow", floorGlowSetting.value).putFloat("floor_reflection", floorReflectionSetting.value).apply()
        Log.i(QuestLog.tag("Settings"), "floor glow ${floorGlowSetting.value}, reflection ${floorReflectionSetting.value}")
    }

    /** Phase 9: the environment, by id. The sky fades over; the choice is saved. */
    private fun setEnvironment(id: String) {
        val spec = environment?.select(id) ?: return
        environmentSetting.value = spec.id
        getSharedPreferences("settings", MODE_PRIVATE).edit().putString("environment", spec.id).apply()
        Log.i(QuestLog.tag("Settings"), "environment ${spec.id}")
    }

    /** The top bar's icon: on to the next environment. */
    private fun nextEnvironment() = setEnvironment(com.questtube.scene.EnvironmentCatalog.next(environmentSetting.value, BuildConfig.DEBUG).id)

    /** How far a playing video dims the sky: 0 not at all, 1 to black. */
    private fun setEnvironmentDim(level: Float) {
        val v = level.coerceIn(0f, 1f)
        environmentDimSetting.value = v
        environment?.dim = v
        getSharedPreferences("settings", MODE_PRIVATE).edit().putFloat("environment_dim", v).apply()
        Log.i(QuestLog.tag("Settings"), "environment dim $v")
    }

    /**
     * Issue #31: how far the pointer reaches, in metres. The app's input is the SDK's Interaction SDK system
     * (`VRFeature`'s default), whose "scene pointer distance" is 5 m unless set; the SDK's simple input system
     * has the same limit under another name, and is set too should the app ever be switched to it.
     */
    private fun setPointerReach(meters: Float): String {
        val isdk = systemManager.tryFindSystem<com.meta.spatial.isdk.IsdkSystem>()
        val simple = systemManager.tryFindSystem<com.meta.spatial.vr.InputSystem>()
        val was = isdk?.getScenePointerDistance() ?: simple?.maxPointerDistance
        isdk?.setScenePointerDistance(meters)
        simple?.maxPointerDistance = meters
        val now = pointerReach()
        if (now == null) Log.w(QuestLog.tag("Input"), "no input system found: pointer reach left as the SDK has it")
        else Log.i(QuestLog.tag("Input"), "pointer reach $now m (was $was m), through ${if (isdk != null) "IsdkSystem" else "InputSystem"}")
        return "pointer reach $now m (was $was m)"
    }

    private fun pointerReach(): Float? = systemManager.tryFindSystem<com.meta.spatial.isdk.IsdkSystem>()?.getScenePointerDistance()
        ?: systemManager.tryFindSystem<com.meta.spatial.vr.InputSystem>()?.maxPointerDistance

    /** Issue #32: the screen's tilt from facing you. Applied at once and saved with the screen's pose. */
    private fun setScreenTilt(degrees: Float) {
        val m = motion ?: return
        m.setTilt(degrees)
        screenTiltSetting.value = m.pose.tiltDegrees
    }

    private fun setAutoplay(on: Boolean) {
        getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("autoplay", on).apply()
        autoplaySetting.value = on
        Log.i(QuestLog.tag("Settings"), "autoplay ${if (on) "on" else "off"}")
    }

    private fun setTopWithTransport(on: Boolean) {
        getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("top_with_transport", on).apply()
        topWithTransportSetting.value = on
        Log.i(QuestLog.tag("Settings"), "top nav with progress bar ${if (on) "on" else "off"}")
    }

    private fun setHideControllers(on: Boolean) {
        getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("hide_controllers", on).apply()
        hideControllersSetting.value = on
        Log.i(QuestLog.tag("Settings"), "hide controllers when not in use ${if (on) "on" else "off"}")
    }

    private fun setCurved(on: Boolean) {
        rig?.setCurved(on)
        setUiLayerZ(UI_Z_INDEX) // the screen page is built again
        getSharedPreferences("screen", MODE_PRIVATE).edit().putBoolean("screen_curved", on).apply()
        curvedSetting.value = on
        Log.i(QuestLog.tag("Screen"), "curved ${if (on) "on" else "off"}")
    }

    /** Issue #56: Blend Mode. On rebuilds the video panel with the edge-fade shader; off puts the old panel back. */
    private fun setBlendMode(on: Boolean) {
        if (blendModeSetting.value == on && ScreenRig.startBlend == on) {
            blendModeSetting.value = on
            return
        }
        blendModeSetting.value = on
        ScreenRig.startBlend = on
        getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean(com.questtube.scene.VideoBlend.PREF_ON, on).apply()
        playback.redrawOnSurface = true
        rig?.rebuildVideo()
        pushBlendShader()
        Log.i(QuestLog.tag("Settings"), "blend mode ${if (on) "on" else "off"}")
    }

    private fun setBlendAmount(amount: Float) {
        val v = com.questtube.scene.VideoBlend.clampAmount(amount)
        blendAmountSetting.value = v
        pushBlendShader()
    }

    private fun saveBlendAmount() {
        getSharedPreferences("settings", MODE_PRIVATE).edit()
            .putFloat(com.questtube.scene.VideoBlend.PREF_AMOUNT, blendAmountSetting.value).apply()
        Log.i(QuestLog.tag("Settings"), "blend amount ${com.questtube.scene.VideoBlend.percentLabel(blendAmountSetting.value)}")
    }

    /** The video panel's material, once the scene object is ready. Rebuilt with the panel. */
    private var blendMaterial: com.meta.spatial.runtime.SceneMaterial? = null
    private var blendMaterialEntity: Entity? = null

    /**
     * The panel shader reads `emissiveFactor.x` as the fade width in UV. `userParam0` never reached
     * this material (seen on the headset, 1 Jan 2027: a hardcoded width faded, the uniform did not).
     * A tick keeps a still value from going stale.
     */
    private fun pushBlendShader() {
        // Off, the picture is the sharp compositor layer. Touching that material (TRANSLUCENT) lets
        // the video's empty alpha hide the whole panel (seen on the headset, 1 Jan 2027).
        if (!blendModeSetting.value) {
            blendMaterial = null
            blendMaterialEntity = null
            return
        }
        blendTick = if (blendTick == 0f) 1f else 0f
        val fade = com.questtube.scene.VideoBlend.fadeWidth(blendModeSetting.value, blendAmountSetting.value)
        val value = com.meta.spatial.core.Vector4(fade, blendTick, 0f, 0f)
        val entity = rig?.panels?.get(com.questtube.screen.PanelId.SCREEN_VIDEO) ?: return
        if (blendMaterialEntity != entity) {
            blendMaterial = null
            blendMaterialEntity = entity
        }
        if (blendMaterial == null) {
            // The scene object is often missing on the first frames after a rebuild; keep asking.
            systemManager.findSystem<com.meta.spatial.toolkit.SceneObjectSystem>().getSceneObject(entity)?.thenAccept { so ->
                if (blendMaterialEntity != entity) return@thenAccept
                val material = so.materials?.firstOrNull() ?: return@thenAccept
                material.setBlendMode(com.meta.spatial.runtime.BlendMode.TRANSLUCENT)
                material.setAttribute("emissiveFactor", value)
                blendMaterial = material
            }
        } else {
            blendMaterial?.setAttribute("emissiveFactor", value)
        }
    }

    private fun openInBrowser(url: String) {
        runCatching { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
            .onFailure { Log.w(QuestLog.tag("Account"), "could not open the browser: ${it.javaClass.simpleName}") }
    }

    private fun describe(s: AppState): String = when (s) {
        is AppState.SignedOut -> "SignedOut" + when { s.error != null -> "(error shown)"; s.code != null -> "(code shown)"; else -> "" }
        is AppState.Browsing -> "Browsing(" + s.stack.joinToString(" > ") { it.page.toString() } + ")"
        is AppState.Watching -> "Watching(${s.videoId}, menus ${if (s.menusVisible) "visible" else "hidden"}" +
            (if (s.over.isEmpty()) "" else ", [" + s.over.joinToString(" > ") { it.page.toString() } + "] over it") + ")"
    }

    /** The page on show: the browsing page, or the page over the video (issue #47); null for the video alone. */
    private fun pageOnShow(s: AppState = store.state.value): Page? = when (s) {
        is AppState.Browsing -> s.page
        is AppState.Watching -> s.overlay
        is AppState.SignedOut -> null
    }

    /** The left panel: navigation while browsing, video details while watching (Phase 5). */
    private fun leftRegistration(): ComposeViewPanelRegistration {
        val size = ScreenLayout.size(PanelId.LEFT)
        return ComposeViewPanelRegistration(
            registrationId = ScreenRig.registrationId(PanelId.LEFT),
            composeViewCreator = { _, context ->
                ComposeView(context).apply {
                    setFadingContent(PanelId.LEFT) {
                        val s by store.state.collectAsState()
                        // Pages over a video (issue #47) have the menu, as browsing does.
                        val menuOver = (s as? AppState.Watching)?.overlay
                        FadeInOnChange(if (menuOver != null) AppState.Browsing::class else s::class) {
                        when (val st = s) {
                            is AppState.Watching -> if (menuOver != null) {
                                LeftNav(menuOver, ::navigate)
                            } else if (st.lan != null) {
                                // P10-5: a file's own facts. The length is the player's when the server gave none.
                                val length by androidx.compose.runtime.produceState(-1L, st.videoId) {
                                    while (true) { value = playback.durationMs; delay(1000) }
                                }
                                // A Matroska file states no frame rate: the player measures it in the first second.
                                val rate by androidx.compose.runtime.produceState<Float?>(null, st.videoId) {
                                    while (value == null) { value = playback.frameRate; delay(1000) }
                                }
                                com.questtube.ui.LanDetailsPanel(st.lan, lanTracks.value?.withFrameRate(rate), length)
                            } else androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                                // What the "Save to…" list learnt of Watch later shows on the card's button too.
                                val e = engagement.value.let { e -> if (e.saved != null) e else e.copy(saved = playlistEdits.watchLater[st.videoId]) }
                                VideoDetailsPanel(
                                    info = watchInfo.value?.takeIf { it.videoId == st.videoId },
                                    active = st.menusVisible,
                                    listState = detailsList.value,
                                    descriptionExpanded = descriptionExpanded,
                                    onChannel = { store.dispatch(Intent.SelectChannel(it)) },
                                    onRetry = { loadWatchInfo(st.videoId) },
                                    actions = DetailsActions(
                                        engagement = e,
                                        notice = engagementNotice.value,
                                        onLike = { press(engagement.value.pressLike()) },
                                        onDislike = { press(engagement.value.pressDislike()) },
                                        onSubscribe = { press(engagement.value.pressSubscribe()) },
                                        onSave = { if (engagement.value.saved == null) engagement.value = e; press(engagement.value.pressSave()) },
                                        onPlaylists = ::openWatchPlaylists,
                                    ),
                                )
                                // Issue #40: the "Save to…" list for the video playing, over the card.
                                playlistEdits.dialog.value?.takeIf { it.videoId == st.videoId }?.let { d ->
                                    PlaylistDialogView(d, onToggle = playlistEdits::toggle, onClose = { playlistEdits.closeDialog() }, inPanel = true)
                                }
                            }
                            is AppState.Browsing -> LeftNav(st.page, ::navigate)
                            is AppState.SignedOut -> PanelPlaceholder("")
                        }
                        }
                    }
                }
            },
            settingsCreator = {
                UIPanelSettings(
                    shape = QuadShapeOptions(width = size.width, height = size.height),
                    display = DpPerMeterDisplayOptions(),
                    style = PanelStyleOptions(), // transparent, so the card's rounded corners show (issue #12)
                )
            },
        )
    }

    /** The top bar (P3-4). Account opens settings, which holds sign-out. */
    private fun topRegistration(): ComposeViewPanelRegistration {
        val size = ScreenLayout.size(PanelId.TOP)
        return ComposeViewPanelRegistration(
            registrationId = ScreenRig.registrationId(PanelId.TOP),
            composeViewCreator = { _, context ->
                ComposeView(context).apply {
                    setFadingContent(PanelId.TOP) {
                        val s by store.state.collectAsState()
                        TopBar(
                            canGoBack = (s as? AppState.Browsing)?.stack?.size?.let { it > 1 } ?: (s is AppState.Watching),
                            onBack = { noteBarActivity(); back(Intent.Back) },
                            onSearch = { noteBarActivity(); store.dispatch(Intent.Navigate(Page.Search("", searchFilters))) },
                            onHome = { noteBarActivity(); goHome() },
                            onAccount = { noteBarActivity(); store.dispatch(Intent.Navigate(Page.Account)) },
                            onSettings = { noteBarActivity(); store.dispatch(Intent.Navigate(Page.Settings)) },
                            onPointerOver = { pointerOnTop = it },
                            onEnvironment = { noteBarActivity(); nextEnvironment() },
                            sleep = sleepTimer.value,
                            onSleep = { noteBarActivity(); onSleepIcon() },
                            onToVideo = if ((s as? AppState.Watching)?.overlay != null) ({ noteBarActivity(); back(Intent.ReturnToVideo) }) else null,
                        )
                    }
                }
            },
            settingsCreator = {
                UIPanelSettings(
                    shape = QuadShapeOptions(width = size.width, height = size.height),
                    display = DpPerMeterDisplayOptions(),
                    style = PanelStyleOptions() // transparent theme: no card behind the bar,
                )
            },
        )
    }

    private fun placeholderRegistration(id: PanelId, lines: (AppState) -> List<String>): ComposeViewPanelRegistration {
        val size = ScreenLayout.size(id)
        return ComposeViewPanelRegistration(
            registrationId = ScreenRig.registrationId(id),
            composeViewCreator = { _, context ->
                ComposeView(context).apply {
                    setContent {
                        val s by store.state.collectAsState()
                        PanelPlaceholder(id.name.lowercase().replaceFirstChar { it.uppercase() }, lines(s))
                    }
                }
            },
            settingsCreator = {
                UIPanelSettings(
                    shape = QuadShapeOptions(width = size.width, height = size.height),
                    display = DpPerMeterDisplayOptions(),
                    style = PanelStyleOptions(themeResourceId = R.style.PanelAppTheme),
                )
            },
        )
    }

    /** The transport panel (P5-2). Its buttons act through [dispatch], like the controller. */
    private fun transportRegistration(): ComposeViewPanelRegistration {
        val size = ScreenLayout.size(PanelId.TRANSPORT)
        return ComposeViewPanelRegistration(
            registrationId = ScreenRig.registrationId(PanelId.TRANSPORT),
            composeViewCreator = { _, context ->
                ComposeView(context).apply {
                    setFadingContent(PanelId.TRANSPORT) {
                        TransportBar(
                            read = ::transportSnapshot,
                            onSeekTo = { noteBarActivity(); dispatch(PlayerIntent.SeekTo(it)) },
                            settings = PlayerSettings(
                                qualities = qualityOptions(started.value),
                                quality = started.value?.selection?.video?.height,
                                speed = speedSetting.value,
                                curved = curvedSetting.value,
                                onQuality = ::setQuality,
                                onSpeed = ::setSpeed,
                                onCurved = ::setCurved,
                                floorGlow = floorGlowSetting.value,
                                floorReflection = floorReflectionSetting.value,
                                onFloorGlow = ::setFloorGlow,
                                onFloorReflection = ::setFloorReflection,
                                onFloorDone = ::saveFloorSettings,
                                floor = floorAdjustSetting.value,
                                onFloor = ::setFloorAdjust,
                            ),
                            menuOpen = transportMenu.value,
                            onMenu = { noteBarActivity(); transportMenu.value = it },
                            onGoLive = { noteBarActivity(); playback.goLive() },
                            onPlayPause = { noteBarActivity(); dispatch(PlayerIntent.TogglePause) },
                            title = playingTitle(),
                            onPointerOver = { pointerOnTransport = it },
                            mono = monoSetting.value,
                            onMono = if (monoButtonShown()) ({ on -> noteBarActivity(); setMono(on) }) else null,
                        )
                    }
                }
            },
            settingsCreator = {
                UIPanelSettings(
                    shape = QuadShapeOptions(width = size.width, height = size.height),
                    display = DpPerMeterDisplayOptions(),
                    style = PanelStyleOptions() // the SDK's transparent theme: nothing drawn behind the bar,
                )
            },
        )
    }

    /**
     * With the menus hidden, the transport bar shows alone while paused (your request, 17 Dec 2026) and for
     * a moment after a seek. Not while the loading or problem page stands in for the video.
     */
    private fun showTransportAlone() =
        transportPinned || SystemClock.elapsedRealtime() < transportPeekUntil ||
            (playback.paused && playback.firstFrameShown && playbackProblem.value == null)

    /**
     * With the menus hidden, the trigger shows the transport bar without pausing, so you can scrub or open
     * Settings while the video plays (your request, 17 Dec 2026). Pressed again away from the bar, it hides it.
     * Pressed on the bar, it is a click on the bar and the bar stays. Issue #60: left alone for 8 s, it hides.
     */
    private fun onTrigger(): String {
        val s = store.state.value as? AppState.Watching ?: return "not watching"
        if (s.menusVisible) return "menus are up"
        // Settings or the sleep timer's dialog is over the video (issues #29, #30): the press is a click there.
        if (s.overlay != null || sleepDialog.value) return "a page is over the video"
        // The top bar is up with the bar, or for the alarm's icon: a press on its icons is a click.
        val onTopBar = pointerOnTop && (topWithTransportSetting.value || sleepTimer.value.ringing)
        if (!showTransportAlone()) {
            if (!onTopBar) {
                transportPinned = true
                transportIdle.opened(SystemClock.elapsedRealtime())
            }
        } else if (!pointerOnTransport && !onTopBar) {
            hideTriggerBars()
        } else {
            noteBarActivity()
        }
        return "bar alone ${showTransportAlone()}"
    }

    /** Hides the bars the trigger opened, and the player menu with them. */
    private fun hideTriggerBars() {
        transportPinned = false
        transportPeekUntil = 0L
        transportMenu.value = false
        transportIdle.closed()
    }

    /** Issue #60: a click on the trigger-opened bars restarts the 8 s wait. */
    private fun noteBarActivity() {
        if (transportPinned) transportIdle.activity(SystemClock.elapsedRealtime())
    }

    /**
     * Issue #60: while the trigger-opened bars are up, a hover on them restarts the wait; 8 s with no
     * click and no hover hides them. Pause still shows the bar on its own.
     */
    private fun tickTransportIdle() {
        if (!transportPinned) return
        val now = SystemClock.elapsedRealtime()
        if (pointerOnTransport || pointerOnTop) transportIdle.activity(now)
        if (!transportIdle.expired(now)) return
        hideTriggerBars()
        Log.i(QuestLog.tag("Input"), "trigger bars hidden: left alone ${com.questtube.input.TransportIdle.IDLE_MS / 1000} s")
    }

    /**
     * The playing video's title for the transport bar, from the same details the left panel shows. Null until
     * they load. Read in composition: [watchInfo] is replaced at every video, which redraws the bar.
     */
    private fun playingTitle(): String? {
        val w = store.state.value as? AppState.Watching ?: return null
        w.lan?.let { return it.title }
        val id = w.videoId
        return watchInfo.value?.takeIf { it.videoId == id }?.page?.details?.title
    }

    private fun transportSnapshot() = resuming.value?.let { r ->
        // While a resume waits (R29) the player is stopped; the bar shows where it will resume.
        TransportSnapshot(r.targetMs.longValue, r.durationMs, 0, playing = false)
    } ?: TransportSnapshot(playback.positionMs, playback.durationMs, playback.bufferedMs, playback.playWhenReady, playback.isLive, playback.behindLiveMs)

    /** One place where controller, transport panel and debug input act on the player. */
    private fun dispatch(intent: PlayerIntent) {
        val r = resuming.value
        if (r != null) {
            // R29: the player is stopped while the resume waits. A seek moves where it will resume.
            fun clamp(ms: Long) = if (r.durationMs > 0) ms.coerceIn(0, r.durationMs) else ms.coerceAtLeast(0)
            when (intent) {
                is PlayerIntent.Seek -> r.targetMs.longValue = clamp(r.targetMs.longValue + intent.steps * PlaybackController.SEEK_STEP_MS)
                is PlayerIntent.SeekTo -> r.targetMs.longValue = clamp(intent.positionMs)
                PlayerIntent.TogglePause -> {}
            }
        } else when (intent) {
            is PlayerIntent.Seek -> playback.seekSteps(intent.steps)
            is PlayerIntent.SeekTo -> playback.seekTo(intent.positionMs)
            PlayerIntent.TogglePause -> playback.togglePause()
        }
        // A, or a click on the bar, counts as activity for the trigger-opened bars (issue #60). Stick seeks do not.
        if (intent !is PlayerIntent.Seek) noteBarActivity()
        // A seek with the menus hidden shows the transport bar for a moment, so you see where you landed.
        val s = store.state.value
        if (intent !is PlayerIntent.TogglePause && s is AppState.Watching && !s.menusVisible) {
            transportPeekUntil = SystemClock.elapsedRealtime() + SEEK_READOUT_MS
        }
        if (r != null) Log.i(QuestLog.tag("Input"), "$intent -> resumes at ${r.targetMs.longValue} ms")
        else Log.i(QuestLog.tag("Input"), "$intent -> position ${playback.positionMs} ms, playing ${playback.playWhenReady}")
    }

    private fun debugCommand(command: String): String? = when (command) {
        "stats" -> playback.sessionLine()
        "projection" -> "projection ${projection.value}, sphere ${immersive.active}, z ${immersive.zIndex}"
        "display" -> displayRate?.describe() ?: "no display system yet"
        "pause" -> { dispatch(PlayerIntent.TogglePause); "playing ${playback.playWhenReady}" }
        "pos" -> "position ${playback.positionMs} ms"
        "bar-title" -> playingTitle()?.let { "bar title: $it" } ?: "no bar title"
        "details" -> watchInfo.value?.let { w ->
            val d = w.page?.details
            val c = w.comments?.state?.value
            if (d == null) "details ${if (w.error != null) "failed" else "loading"}"
            else "details: channel ${d.channel != null}, views ${d.views != null}, description ${d.description?.length ?: 0} chars " +
                "(expanded ${descriptionExpanded.value}), comments ${c?.comments?.size ?: "off"} in ${c?.pages ?: 0} pages" +
                (if (c?.endReached == true) ", end" else "") + ", list at item ${detailsList.value.firstVisibleItemIndex}"
        } ?: "not watching"
        "engagement" -> engagement.value.let { e -> "rating ${e.rating ?: "?"}, subscribed ${e.subscribed ?: "?"}, saved ${e.saved ?: "?"}, " +
            "pending ${e.pending.ifEmpty { null } ?: "-"}, notice ${engagementNotice.value ?: "-"}" }
        "like" -> { press(engagement.value.pressLike()); "pressed Like" }
        "dislike" -> { press(engagement.value.pressDislike()); "pressed Dislike" }
        "subscribe" -> { press(engagement.value.pressSubscribe()); "pressed Subscribe" }
        "save" -> { press(engagement.value.pressSave()); "pressed Save" }
        "fail-next-write" -> { failNextWrite = true; "the next write will be refused before sending" }
        "golive" -> { playback.goLive(); "jumped to live" }
        // As if YouTube refused the stream with 403 now (R29), without asking YouTube for anything.
        "fake-403" -> { onPlaybackError(PlaybackController.Failure(403, false, "ERROR_CODE_IO_BAD_HTTP_STATUS", playback.positionMs)); "fake 403 at ${playback.positionMs} ms" }
        "resuming" -> resuming.value?.let { "resumes at ${it.targetMs.longValue} ms in ${(it.atMs - SystemClock.elapsedRealtime()) / 1000} s" } ?: "not waiting"
        "history" -> "history reporting: $historyStatus"
        "problem" -> "problem: ${playbackProblem.value ?: "-"}, offers next $problemOffersNext, network tries $networkAttempts"
        "play-next" -> if (playbackProblem.value != null && problemOffersNext) { playNextAfterProblem(); "playing next" } else "no problem offering next"
        "menu" -> { transportMenu.value = !transportMenu.value; "player menu open ${transportMenu.value}" }
        "qualities" -> qualityOptions(started.value).joinToString { it.label }.ifEmpty { "none" } +
            ", playing ${started.value?.selection?.video?.let { "${it.height}p${it.fps} ${it.codec}" } ?: "-"}, speed ${playback.speed}" +
            if (playback.mono) ", mono" else ""
        "upnext" -> (store.state.value as? AppState.Watching)?.let { w ->
            val q = playQueue.value
            val ids = q?.let { queueVideos(it).map { v -> v.id } }
            val related = watchInfo.value?.takeIf { it.videoId == w.videoId }?.related?.state?.value
            "up next: " + (if (q != null) "${if (w.lan != null) "folder" else "playlist"} ${ids!!.indexOf(w.videoId) + 1} of ${ids.size}" else "no playlist") +
                ", related ${related?.items?.size ?: 0} in ${related?.pages ?: 0} pages, next ${UpNext.next(ids, w.videoId, relatedIds(w.videoId)) ?: "-"}" +
                ", autoplay ${autoplaySetting.value}"
        } ?: "not watching"
        "next" -> playNext("next")?.let { "next: $it" } ?: "nothing up next"
        "previous" -> playPrevious()?.let { "previous: $it" } ?: "restarted"
        "more-related" -> watchInfo.value?.related?.let { it.loadMore(); "asked for more related" } ?: "no related"
        "expand" -> { descriptionExpanded.value = !descriptionExpanded.value; "description expanded ${descriptionExpanded.value}" }
        "more-comments" -> watchInfo.value?.comments?.let { it.loadMore(); "asked for more comments" } ?: "no comments"
        "channel-row" -> watchInfo.value?.page?.details?.channelId?.let { store.dispatch(Intent.SelectChannel(it)); "opened the channel" } ?: "no channel"
        "transport" -> transportSnapshot().let {
            "${TransportTime.label(it.positionMs, it.durationMs)} / ${TransportTime.label(it.durationMs)}, " +
                "buffered ${TransportTime.label(it.bufferedMs, it.durationMs)}, playing ${it.playing}, " +
                "bar alone ${showTransportAlone()}, " +
                (if (it.live) "live, ${TransportTime.liveLabel(it.behindMs)} (behind ${it.behindMs / 1000} s of a ${it.durationMs / 1000} s window), " else "") +
                "re-resolved ${reResolved != null}, problem ${playbackProblem.value ?: "-"}"
        }
        "probe" -> { probeTestList(TestVideos.ALL); "probe started" }
        "run-tests" -> { runPlaybackTests(); "playback tests started" }
        "stop" -> { testJob?.cancel(); playback.stop(); directPlayback = false; "stopped" }
        "state" -> describe(store.state.value)
        "b" -> { back(Intent.PressB); describe(store.state.value) }
        "trigger" -> onTrigger()
        "bar" -> "bar pinned $transportPinned, peek ${SystemClock.elapsedRealtime() < transportPeekUntil}, " +
            "idle ${transportIdle.remainingMs(SystemClock.elapsedRealtime())?.let { "${it} ms" } ?: "off"}, " +
            "alone ${showTransportAlone()}"
        "list" -> "screen list at row ${screenList.firstVisibleItemIndex + 1}, pointer over ${ListFocus.hovered?.name ?: "no list"}"
        "screen" -> motion?.let { "${it.describe()}, facing off by ${"%.1f".format(it.facingErrorDegrees())}°" } ?: "no rig"
        "doctor" -> runDoctor()
        "diagnostics-run" -> { runDiagnostics(); "diagnostics page: checks running ${diagnosticsRunning.value}" }
        "fail-next" -> { failNext = true; "the next page request will fail" }
        "refresh" -> pageOnShow()?.let(::sourceFor)?.let { refresh(it); "refreshing ${it.key}" } ?: "not on a grid page"
        "retry" -> if (playbackProblem.value != null) { playbackProblem.value = null; problemRetry(); "retrying the video at ${stoppedAtMs / 1000} s" }
            else pageOnShow()?.let(::sourceFor)?.let { it.pager.retry(); "retrying ${it.key}" } ?: "not on a grid page"
        "enter" -> pageOnShow()?.let { it as? Page.Search }?.let {
            // As if enter were pressed in the search bar.
            searchText.value.trim().takeIf(String::isNotEmpty)?.let { q -> intent(Intent.Navigate(Page.Search(q, it.filters))) } ?: "search bar empty"
        } ?: "not on search"
        // Issue #37: the watched marks on the page showing: YouTube's own, and those from this run of the app.
        "watched" -> pageOnShow()?.let(::sourceFor)?.pager?.state?.value?.items?.filterIsInstance<VideoItem>()?.let { videos ->
            val marks = videos.mapNotNull { v -> com.questtube.state.WatchProgress.shown(v.watchedPercent, watchedHere[v.id])?.let { v.id to it } }
            "${marks.size} of ${videos.size} videos marked (${videos.count { it.watchedPercent != null }} by YouTube, ${videos.count { watchedHere[it.id] != null }} from this run): " +
                marks.take(12).joinToString(" ") { (id, p) ->
                    val v = videos.first { it.id == id }
                    // Where it would start: this run's own point, else the tile's (n of the grid, from 1, for `open n`).
                    "${videos.indexOf(v) + 1}:$id=$p%@${(leftAtMs[id] ?: com.questtube.state.WatchProgress.tileResumeMs(v.resumeSeconds, v.watchedPercent, v.duration)) / 1000}s"
                }
        } ?: "not on a grid page; ${watchedHere.size} videos watched in this run"
        // Issue #36: what the search page is filtered by. `search-filter <word>...` sets it.
        "search-filter" -> pageOnShow()?.let { it as? Page.Search }
            ?.let { "search \u201c${it.query}\u201d, filters ${it.filters.key}, bar \u201c${searchText.value.replace("\n", "\\n")}\u201d" }
            ?: "not on search; the next search starts with ${searchFilters.key}"
        // How many requests have gone to YouTube: unchanged across a file from a media server (R43).
        "requests" -> "requests to YouTube since the app started: ${innerTubeRequests.get()} to its API, ${NewPipeResolver().requestCount} by the stream lookup"
        // The grid's next page, as scrolling near its end asks for it.
        "more" -> pageOnShow()?.let(::sourceFor)?.let { it.pager.loadMore(); "asked for more of ${it.key}" } ?: "not on a grid page"
        "feed" -> pageOnShow()?.let(::sourceFor)?.let { src ->
            src.pager.state.value.let { f ->
                "${src.key}: ${f.items.size} items (fingerprint ${"%08x".format(f.items.map { it.id }.hashCode())}), ${f.pages} pages${if (f.loading) ", loading" else ""}${if (f.endReached) ", end" else ""}" +
                    "${f.error?.let { ", error" } ?: ""}${f.title?.let { ", titled" } ?: ""}; grid at item ${gridFor(src.key).firstVisibleItemIndex}"
            }
        } ?: "not on a grid page"
        "ctrl" -> controllerInput?.lastPose?.let { p ->
            val f = p.forward()
            val aim = com.questtube.screen.Aim.of(f.x, f.y, f.z)
            "controller at ${"%.2f, %.2f, %.2f".format(p.t.x, p.t.y, p.t.z)}, forward ${"%.2f, %.2f, %.2f".format(f.x, f.y, f.z)}, " +
                "aim yaw ${"%.1f".format(aim.yawDegrees)} pitch ${"%.1f".format(aim.pitchDegrees)}"
        } ?: "no controller pose yet"
        // Issue #45: whether the controllers and hands are drawn, and the setting that hides them.
        "controllers" -> "controllers ${if (controllerInput?.controllersShown != false) "shown" else "hidden"}, hide when not in use ${hideControllersSetting.value}"
        "hide-controllers on", "hide-controllers off" -> { setHideControllers(command.endsWith("on")); "hide controllers when not in use ${hideControllersSetting.value}" }
        "reset-screen" -> { motion?.reset(); motion?.describe() ?: "no rig" }
        // Issue #31: how far the pointer reaches, as the SDK's input system has it now.
        "pointer" -> "pointer reach ${pointerReach()} m, screen at most ${ScreenPlacement.MAX_DISTANCE_METERS} m; " +
            "pointer over: top bar $pointerOnTop, transport $pointerOnTransport, list ${ListFocus.hovered?.name ?: "none"}; " +
            "the stick scrolls ${ListFocus.always?.let { n -> "$n wherever the pointer is (${ListFocus.byName[n]?.where() ?: "not on show"})" } ?: "only a list under the pointer"}"
        // Where the headset says your head is: what a grab and Recenter face the screen to (issue #32).
        "head" -> scene.getViewerPose().t.let { "head at ${"%.2f, %.2f, %.2f".format(it.x, it.y, it.z)}" }
        // Issue #29. `sleep` reports; `sleep icon` presses the top bar's icon; `sleep more` and `sleep less` are
        // the dialog's spinner; `sleep start` and `sleep cancel` its buttons; `sleep start <seconds>` starts a
        // short one, so a check does not take half an hour.
        "sleep" -> sleepTimer.value.let { t ->
            "sleep timer ${t.phase}, ${t.minutes} min chosen, ${t.label(SystemClock.elapsedRealtime()) ?: "-"} left, dialog ${if (sleepDialog.value) "open at ${sleepDraft.intValue} min" else "closed"}, " +
                "sound ${sleepAlarm.playing}, flash ${environment?.alarm}, paused the video $pausedForSleep, headset ${if (headsetOn) "on" else "off"}"
        }
        "sleep icon" -> onSleepIcon()
        "sleep more" -> { sleepDraft.intValue = com.questtube.state.SleepTimer.step(sleepDraft.intValue, 1); "box ${sleepDraft.intValue} min" }
        "sleep less" -> { sleepDraft.intValue = com.questtube.state.SleepTimer.step(sleepDraft.intValue, -1); "box ${sleepDraft.intValue} min" }
        "sleep start" -> { startSleepTimer(sleepDraft.intValue); "timer started for ${sleepTimer.value.minutes} min" }
        "sleep cancel" -> { cancelSleepTimer(); "timer cancelled" }
        "curved on" -> { setCurved(true); "curved on" }
        "curved off" -> { setCurved(false); "curved off" }
        "autoplay on" -> { setAutoplay(true); "autoplay on" }
        "autoplay off" -> { setAutoplay(false); "autoplay off" }
        "top-with-bar on" -> { setTopWithTransport(true); "top nav with progress bar on" }
        "top-with-bar off" -> { setTopWithTransport(false); "top nav with progress bar off" }
        "settings" -> "curved ${curvedSetting.value}, autoplay ${autoplaySetting.value}, top with bar ${topWithTransportSetting.value}, " +
            "blend ${if (blendModeSetting.value) "on ${com.questtube.scene.VideoBlend.percentLabel(blendAmountSetting.value)}" else "off"}, " +
            "version ${BuildConfig.VERSION_NAME}, sign-out asking ${confirmingSignOut.value}"
        "blend on" -> { setBlendMode(true); "blend mode on, ${com.questtube.scene.VideoBlend.percentLabel(blendAmountSetting.value)}" }
        "blend off" -> { setBlendMode(false); "blend mode off" }
        "signout-ask" -> { confirmingSignOut.value = true; "sign-out confirmation showing" }
        // Store intents, the same ones real input sends (03-architecture.md section 7).
        "menus" -> intent(Intent.PressB)
        "hold-b" -> intent(Intent.HoldB)
        "back" -> { back(Intent.Back); describe(store.state.value) }
        "home" -> { goHome(); describe(store.state.value) }
        // Issue #47: the top bar's "Back to video", closing every page over the video.
        "to-video" -> { back(Intent.ReturnToVideo); describe(store.state.value) }
        "signout" -> intent(Intent.SignOut)
        // P7-0: saved accounts. `accounts` lists them (numbered from 1); `switch <n>` uses one; `add-account` asks for a code.
        "accounts" -> account.savedAccounts().let { saved ->
            "in use ${auth.storedHandle() ?: "none"}; saved " + saved.mapIndexed { i, a -> "${i + 1} ${a.handle ?: "?"}" }.ifEmpty { listOf("none") }.joinToString(", ")
        }
        "add-account" -> intent(Intent.AddAccount)
        // Issues #6, #7: the thumbnail buttons, by video ID. Writes go through the same guard as a press.
        "playlist-dialog" -> playlistEdits.dialog.value?.let { d ->
            "${d.videoId}: " + (d.options?.joinToString(", ") { o -> "${o.playlistId}${if (o.contains) " [x]" else ""}${if (o.playlistId in d.pending) " (busy)" else ""}" }
                ?: if (d.failed) "failed" else "loading") + (d.notice?.let { n -> "; $n" } ?: "")
        } ?: "no playlist dialog"
        // Issues #20, #21: `hide-tiles` says which tiles on the grid offer Hide; `hide <n>` opens it on the nth;
        // `hide-pick not-interested|channel|confirm|back` presses in it (writes: test account only); `hide-dialog`.
        "hide-tiles" -> pageOnShow()?.let(::sourceFor)?.pager?.state?.value?.items
            ?.filterIsInstance<VideoItem>()?.let { v -> "${v.count { it.feedback != null }} of ${v.size} videos offer Hide: " +
                v.mapIndexedNotNull { i, it -> it.feedback?.let { f -> "${i + 1} ${it.id} ($f)" } }.take(8).joinToString(", ") } ?: "no grid"
        "hide-dialog" -> tileFeedback.dialog.value?.let { d ->
            "${d.video.id} (${d.video.channel}) confirming channel ${d.confirmingChannel}, pending ${d.pending}${d.notice?.let { n -> "; $n" } ?: ""}"
        } ?: "no hide dialog"
        "hide-pick not-interested" -> { tileFeedback.send(com.questtube.browse.HideKind.NOT_INTERESTED); "sent" }
        "hide-pick channel" -> { tileFeedback.askChannel(true); "asking to confirm" }
        "hide-pick confirm" -> { tileFeedback.send(com.questtube.browse.HideKind.CHANNEL); "sent" }
        "hide-pick back" -> { tileFeedback.askChannel(false); "back" }
        else -> if (command.startsWith("blend ")) {
            val n = command.removePrefix("blend ").trim().toFloatOrNull()
            if (n == null) "blend takes on, off, or a fade from 0 to 1 (or 0 to 100)"
            else {
                setBlendMode(true)
                setBlendAmount(if (n > 1f) n / 100f else n)
                saveBlendAmount()
                "blend mode on, ${com.questtube.scene.VideoBlend.percentLabel(blendAmountSetting.value)}"
            }
        } else if (command.startsWith("hide ")) {
            val n = command.removePrefix("hide ").trim().toIntOrNull()
            val items = pageOnShow()?.let(::sourceFor)?.pager?.state?.value?.items
            val v = (if (n != null && items != null) items.getOrNull(n - 1) else null) as? VideoItem
            when {
                v == null -> "no video tile $n here"
                v.feedback == null -> "${v.id} offers no Hide"
                else -> { playlistEdits.closeDialog(); tileFeedback.open(v); "hide dialog open on ${v.id} (${v.channel}), ${v.feedback}" }
            }
        } else if (command.startsWith("sleep start ")) {
            val s = command.removePrefix("sleep start ").trim().toLongOrNull()
            if (s == null || s < 1) "sleep start takes seconds" else { startSleepTimer(sleepTimer.value.minutes, s * 1000); "timer started for $s s" }
        } else if (command.startsWith("pointer ")) {
            // `pointer <metres>`: sets the reach, to see the fault of issue #31 come back at the SDK's 5 m.
            val m = command.removePrefix("pointer ").trim().toFloatOrNull()
            if (m == null || m <= 0f) "pointer takes metres" else setPointerReach(m)
        } else if (command.startsWith("tilt ")) {
            // Issue #32: `tilt <degrees>`: the Settings page's Screen tilt, set outright.
            val d = command.removePrefix("tilt ").trim().toFloatOrNull()
            if (d == null) "tilt takes degrees" else { setScreenTilt(d); motion?.describe() ?: "no rig" }
        } else if (command.startsWith("skip ")) {
            // What a push of the stick does on a Short, without a controller. Ignores whether the video is a Short.
            onSkip(if (command.removePrefix("skip ").trim() == "-1") -1 else 1)
        } else if (command.startsWith("wl ")) {
            val id = command.removePrefix("wl ").trim()
            playlistEdits.toggleWatchLater(id); "Watch later toggle sent for $id, known ${playlistEdits.watchLater[id]}"
        } else if (command == "try-now") {
            // R29: what "Try now" on the waiting page does.
            resumeNow()
        } else if (command == "watch-playlists") {
            // Issue #40: what a press on the card's bookmark does, for the video playing.
            openWatchPlaylists()
        } else if (command.startsWith("playlists ")) {
            val id = command.removePrefix("playlists ").trim()
            playlistEdits.openDialog(id, id); "playlist dialog opening for $id"
        } else if (command.startsWith("playlist-toggle ")) {
            playlistEdits.toggle(command.removePrefix("playlist-toggle ").trim()); "toggle sent"
        } else if (command.startsWith("seekto ")) {
            val seconds = command.removePrefix("seekto ").trim().toLongOrNull()
            if (seconds == null) "seekto takes seconds"
            else { dispatch(PlayerIntent.SeekTo(seconds * 1000)); "position ${playback.positionMs} ms" }
        } else if (command.startsWith("seek ")) {
            // `seek +10` or `seek -30`: whole 10 s steps, as the stick sends them.
            val seconds = command.removePrefix("seek ").trim().removePrefix("+").toIntOrNull()
            if (seconds == null || seconds % 10 != 0) "seek takes a multiple of 10 seconds"
            else { dispatch(PlayerIntent.Seek(seconds / 10)); "position ${playback.positionMs} ms" }
        } else if (command == "sphere on" || command == "sphere off") {
            immersive.allow360 = command.endsWith("on")
            "360 sphere ${if (immersive.allow360) "on for the next 360 video" else "off"}"
        } else if (command.startsWith("sphere-yaw ")) {
            val deg = command.removePrefix("sphere-yaw ").trim().toFloatOrNull()
            if (deg == null) "sphere-yaw takes degrees" else {
                immersive.yawOffset = deg
                immersive.rebuild(scene.getViewerPose().t, com.questtube.screen.ScreenRig.YAW_SIGN * (motion?.pose?.yawDegrees ?: 0f))
                "sphere yaw offset $deg"
            }
        } else if (command.startsWith("ui-z ")) {
            // P8-3 experiment: the UI panels' layer order, so the 360/180 layer can sit between them and the eye buffer.
            val z = command.removePrefix("ui-z ").trim().toIntOrNull()
            if (z == null) "ui-z takes a number" else { setUiLayerZ(z); "ui panels z $z" }
        } else if (command.startsWith("sphere-z ")) {
            // P8-2 experiments: the 360 sphere's layer order, rebuilt at once.
            val z = command.removePrefix("sphere-z ").trim().toIntOrNull() ?: return "sphere-z takes a number"
            immersive.zIndex = z
            immersive.rebuild(scene.getViewerPose().t, com.questtube.screen.ScreenRig.YAW_SIGN * (motion?.pose?.yawDegrees ?: 0f))
            "sphere z $z, active ${immersive.active}"
        } else if (command.startsWith("type ")) {
            // `type <text>`: as if typed into the search bar (suggestions follow after a pause).
            searchText.value = command.removePrefix("type ")
            "search bar: ${searchText.value}"
        } else if (command == "floor-debug on" || command == "floor-debug off") {
            floor?.let { it.debugView = command.endsWith("on"); it.describe() + ", debug view ${it.debugView}" } ?: "no floor yet"
        } else if (command.startsWith("switch ")) {
            val n = command.removePrefix("switch ").trim().toIntOrNull()
            val saved = account.savedAccounts()
            val target = n?.let { saved.getOrNull(it - 1) } ?: return "switch takes a number from `accounts`"
            account.switchTo(target.id)
            "switching to ${target.handle ?: "saved account $n"}"
        } else if (command.startsWith("env-dim")) {
            // `env-dim <0..1>`: how far a playing video dims the sky. Saved, as Settings does.
            val e = environment ?: return "no environment yet"
            command.removePrefix("env-dim").trim().toFloatOrNull()?.let { setEnvironmentDim(it); e.describe() } ?: "env-dim takes 0 to 1"
        } else if (command.startsWith("env-yaw")) {
            // `env-yaw <degrees>`: turns the sky, for finding an environment's front. Not saved.
            val e = environment ?: return "no environment yet"
            command.removePrefix("env-yaw").trim().toFloatOrNull()?.let { e.yawOffsetDegrees = it; e.describe() } ?: "env-yaw takes degrees"
        } else if (command.startsWith("env-look")) {
            // `env-look <dither> [horizon from] [horizon to]`: shader tuning. Not saved.
            val e = environment ?: return "no environment yet"
            val n = command.removePrefix("env-look").trim().split(' ').filter(String::isNotEmpty).map { it.toFloatOrNull() }
            if ((n.size != 1 && n.size != 3) || n.any { it == null }) "env-look takes dither and an optional horizon pair"
            else {
                e.dither = n[0]!!
                e.horizonOverride = if (n.size == 3) n[1]!! to n[2]!! else null
                e.describe()
            }
        } else if (command == "env" || command.startsWith("env ")) {
            // `env` reports; `env <id>` chooses and saves, as the picker does; `env next` is the top bar's icon.
            val e = environment ?: return "no environment yet"
            val arg = command.removePrefix("env").trim()
            when {
                arg.isEmpty() -> e.describe()
                arg == "next" -> { nextEnvironment(); e.describe() }
                com.questtube.scene.EnvironmentCatalog.byId(arg, BuildConfig.DEBUG).id != arg -> "no environment $arg; ${e.describe()}"
                else -> { setEnvironment(arg); e.describe() }
            }
        } else if (command.startsWith("floor-adjust")) {
            // Issue #19: `floor-adjust` reports; `floor-adjust <height m> <tilt °>` sets and saves, as Settings does.
            val f = floor ?: return "no floor yet"
            val n = command.removePrefix("floor-adjust").trim().split(' ').filter(String::isNotEmpty).map { it.toFloatOrNull() }
            when {
                n.isEmpty() -> f.describe()
                n.size != 2 || n.any { it == null } -> "floor-adjust takes height in metres and tilt in degrees, such as 0.3 10"
                else -> { setFloorAdjust(com.questtube.scene.FloorAdjust(n[0]!!, n[1]!!)); f.describe() }
            }
        } else if (command.startsWith("floor-reflect")) {
            // `floor-reflect <scale>`: the reflection's brightness.
            val f = floor ?: return "no floor yet"
            command.removePrefix("floor-reflect").trim().toFloatOrNull()?.let { setFloorReflection(it / FLOOR_REFLECTION_MAX); saveFloorSettings(); f.describe() } ?: "floor-reflect takes a scale, such as 0.85"
        } else if (command.startsWith("floor-light")) {
            // `floor-light <scale>`: the light pool under the screen, apart from the reflection.
            val f = floor ?: return "no floor yet"
            command.removePrefix("floor-light").trim().toFloatOrNull()?.let { setFloorGlow(it / FLOOR_LIGHT_MAX); saveFloorSettings(); f.describe() } ?: "floor-light takes a scale, such as 0.5"
        } else if (command.startsWith("floor-glow")) {
            // `floor-glow <strength> [gain]`: the glow's strength (its reach and brightness) and a gain on its colour.
            val f = floor ?: return "no floor yet"
            val n = command.removePrefix("floor-glow").trim().split(' ').filter(String::isNotEmpty).map { it.toFloatOrNull() }
            if (n.isEmpty() || n.size > 2 || n.any { it == null }) "floor-glow takes strength and an optional gain"
            else { f.strength = n[0]!!; n.getOrNull(1)?.let { f.gain = it }; f.describe() }
        } else if (command.startsWith("floor")) {
            // `floor` reports; `floor <base>` sets the floor's own colour, linear grey.
            val f = floor ?: return "no floor yet"
            val arg = command.removePrefix("floor").trim()
            if (arg.isEmpty()) f.describe()
            else arg.toFloatOrNull()?.let { f.base = it; f.describe() } ?: "floor takes a linear grey, such as 0.008"
        } else if (command.startsWith("grid ")) {
            // `grid <n>`: scrolls the grid showing to its nth tile (from 1), as the stick would, to check that Back keeps the place.
            val n = command.removePrefix("grid ").trim().toIntOrNull()
            val src = pageOnShow()?.let(::sourceFor)
            if (n == null || src == null) "grid takes a tile's number, on a grid page"
            else { scope.launch { gridFor(src.key).scrollToItem(n - 1) }; "scrolling ${src.key} to tile $n" }
        } else if (command.startsWith("open ")) {
            // `open <n>`: select the nth tile (from 1) on the grid showing, as a click would.
            val n = command.removePrefix("open ").trim().toIntOrNull()
            val items = pageOnShow()?.let(::sourceFor)?.pager?.state?.value?.items
            val item = if (n != null && items != null) items.getOrNull(n - 1) else null
            if (item == null) "no tile $n here" else { select(item); describe(store.state.value) }
        } else if (command.startsWith("drop-connection ")) {
            // Debug: every new media request fails as a lost connection would, for this many seconds.
            val s = command.removePrefix("drop-connection ").trim().toLongOrNull()
            if (s == null) "drop-connection takes seconds"
            else { com.questtube.playback.DroppableDataSource.droppedUntil = System.currentTimeMillis() + s * 1000; "media requests fail for $s s" }
        } else if (command.startsWith("quality ")) {
            val h = command.removePrefix("quality ").trim().removeSuffix("p").toIntOrNull()
            if (h == null || qualityOptions(started.value).none { it.height == h }) "no quality $h here"
            else { setQuality(h); "quality ${h}p from ${playback.positionMs} ms" }
        } else if (command.startsWith("speed ")) {
            val x = command.removePrefix("speed ").trim().removeSuffix("x").toFloatOrNull()
            if (x == null || x !in com.questtube.ui.SPEEDS) "speed takes one of ${com.questtube.ui.SPEEDS}" else { setSpeed(x); "speed $x" }
        } else if (command == "mono" || command.startsWith("mono ")) {
            val arg = command.removePrefix("mono").trim()
            when (arg) {
                "" -> "mono ${if (playback.mono) "on" else "off"}, ${monoVideos.size} videos in the list"
                "on", "off" -> {
                    if (store.state.value !is AppState.Watching) "not watching"
                    else { setMono(arg == "on"); "mono $arg, ${monoVideos.size} videos in the list" }
                }
                else -> "mono takes on or off"
            }
        } else if (command.startsWith("drag ")) {
            // `drag <yaw> <pitch>` in degrees: one whole grab, through the same logic as grip.
            val parts = command.removePrefix("drag ").trim().split(" ").mapNotNull { it.toFloatOrNull() }
            if (parts.size != 2) "drag takes yaw and pitch in degrees"
            else motion?.let { it.debugDrag(parts[0], parts[1]); it.describe() } ?: "no rig"
        } else if (command.startsWith("hover ")) {
            // Debug: act as if the pointer rested on a list (`hover screen`) or on nothing (`hover none`).
            // A sideways list (`hover playlists`) takes the stick's left/right instead; `side -1|0|+1` holds it.
            val name = command.removePrefix("hover ").trim()
            val t = if (name == "none") null else ListFocus.byName[name]
            if (t?.sideways == true) ListFocus.debugSideways = t
            else { ListFocus.debugTarget = t; if (t == null) ListFocus.debugSideways = null }
            "hover ${ListFocus.debugTarget?.name ?: "none"}, sideways ${ListFocus.debugSideways?.let { "${it.name} at ${it.where()}" } ?: "none"}"
        } else if (command.startsWith("side ")) {
            val d = command.removePrefix("side ").trim().removePrefix("+").toIntOrNull()?.coerceIn(-1, 1)
            if (d == null) "side takes -1, 0 or +1" else { motion?.sideways = d; "side $d" }
        } else if (command.startsWith("depth ")) {
            // Hold the stick's forward/back axis: `depth -1` (closer), `depth +1` (farther), `depth 0` (release).
            val d = command.removePrefix("depth ").trim().removePrefix("+").toIntOrNull()?.coerceIn(-1, 1)
            if (d == null) "depth takes -1, 0 or +1" else { motion?.depth = d; "depth $d" }
        } else if (command.startsWith("goto ")) {
            val page = pageFor(command.removePrefix("goto ").trim())
            if (page == null) "unknown page" else { navigate(page); describe(store.state.value) }
        } else if (command.startsWith("select ")) {
            intent(Intent.SelectVideo(command.removePrefix("select ").trim()))
        } else if (command.startsWith("channel ")) {
            intent(Intent.SelectChannel(command.removePrefix("channel ").trim()))
        } else if (command == "lan" || command.startsWith("lan ")) {
            lanCommand(command.removePrefix("lan").trim())
        } else if (command.startsWith("play ")) {
            val args = command.removePrefix("play ").trim().split(' ')
            val id = args[0]
            val maxHeight = args.getOrNull(1)?.toIntOrNull()
            // A third word picks one resolver for the spike: `vr` or `np`.
            val target = when (args.getOrNull(2)) {
                "vr" -> YouTubePlayback(playback, AndroidVrResolver(innerTube))
                "np" -> YouTubePlayback(playback, NewPipeResolver())
                else -> youTubePlayback
            }
            testJob?.cancel()
            directPlayback = store.state.value !is AppState.Watching
            applyMonoFor(id)
            testJob = scope.launch { target.play(id, maxHeight, "$id ${maxHeight ?: "auto"} ${args.getOrNull(2) ?: "chain"}") }
            "play requested"
        } else if (command.startsWith("search-filter ")) {
            // `search-filter popularity vr180 week`: any of the sort, format and uploaded names; `none` clears.
            val page = pageOnShow() as? Page.Search ?: return "not on search"
            val f = com.questtube.ui.SearchFilterWords.apply(page.filters, command.removePrefix("search-filter "))
                ?: return "search-filter takes none, anytime, or the names of a sort, a format and an upload date"
            refineSearch(page, f)
            describe(store.state.value)
        } else if (command.startsWith("probe ")) {
            val ids = command.removePrefix("probe ").split(' ').filter { it.length == 11 }
            probeTestList(ids.map { it to it })
            "probe started"
        } else null
    }

    private fun intent(i: Intent): String {
        store.dispatch(i)
        return describe(store.state.value)
    }

    /**
     * Debug, Phase 10: the Network page without a controller. `lan` reports the servers; `lan scan` is the
     * page's Scan again; `lan add <address>` its Add; `lan open <n>` opens the nth server (from 1) and
     * `lan forget <n>` forgets it; `lan tracks` says what the player read from the file playing; `lan url
     * <address>` plays a plain address outside any page, to try the network rule. Folders and files are
     * opened with `open <n>`, like any grid. Answers carry counts and kinds, never a name or an address.
     */
    private fun lanCommand(args: String): String {
        val servers = lan.state.value
        val word = args.substringBefore(' ')
        val rest = args.substringAfter(' ', "").trim()
        fun nth(): com.questtube.lan.LanServer? = rest.toIntOrNull()?.let { servers.servers.getOrNull(it - 1) }
        return when (word) {
            "" -> "${servers.servers.size} servers (${servers.servers.count { it.online == true }} answering, ${servers.servers.count { it.online == false }} not)" +
                (if (servers.scanning) ", scanning" else "") + (if (servers.adding) ", adding" else "") + (if (servers.scanned) ", scanned" else ", not scanned yet") +
                ", notice ${servers.notice ?: "-"}"
            "scan" -> { lan.scan(); "scan asked for" }
            "add" -> if (rest.isEmpty()) "lan add takes an address" else { lan.add(rest); "add asked for" }
            "open" -> nth()?.let { s -> if (s.online != true) "that server is not answering" else intent(Intent.Navigate(lan.root(s))) } ?: "lan open takes a server's number, 1 to ${servers.servers.size}"
            "forget" -> nth()?.let { lan.forget(it.id); "forgotten; ${lan.state.value.servers.size} left" } ?: "lan forget takes a server's number, 1 to ${servers.servers.size}"
            "tracks" -> lanTracks.value?.let { t ->
                "picture ${t.pictureLine() ?: "none"} (${if (t.pictureCantPlay) "NOT playable" else "playable"}); sound ${t.soundLine() ?: "none"} " +
                    "(${if (t.soundCantPlay) "NOT playable" else "playable"}); silent allowed ${lanSilentOk != null}"
            } ?: "no file's tracks read"
            "url" -> if (!rest.startsWith("http://") && !rest.startsWith("https://")) "lan url takes an http address"
                else if (store.state.value is AppState.Watching) "leave the video first (hold-b), then play"
                else {
                    testJob?.cancel()
                    playbackProblem.value = null
                    directPlayback = true
                    playback.play(rest, "lan url")
                    "playing lan url"
                }
            else -> "lan takes nothing, scan, add, open, forget, tracks or url"
        }
    }

    private fun pageFor(name: String): Page? = when (name.substringBefore(' ')) {
        "home" -> Page.Home
        "subscriptions" -> Page.Subscriptions
        "watchlater" -> Page.WatchLater
        "history" -> Page.History
        "liked" -> Page.Liked
        "playlists" -> Page.Playlists
        "channels" -> Page.Channels
        "shorts" -> Page.Shorts
        "settings" -> Page.Settings
        "account" -> Page.Account
        "diagnostics" -> Page.Diagnostics
        "network" -> Page.Network
        "search" -> Page.Search(name.substringAfter(' ', ""), searchFilters)
        "playlist" -> name.substringAfter(' ', "").takeIf { it.isNotBlank() }?.let { Page.Playlist(it) }
        else -> null
    }

    /** P2-3: the 8K video at each level, then every test video at its highest decodable level. */
    private fun runPlaybackTests() {
        testJob?.cancel()
        directPlayback = true
        val eightK = TestVideos.ALL.first { it.second == "8K" }.first
        val runs = listOf(1080, 1440, 2160, 4320).map { Triple(eightK, "8K", it as Int?) } +
            TestVideos.ALL.map { (id, name) -> Triple(id, name, null as Int?) }
        val results = java.io.File(getExternalFilesDir(null), "playback-tests.txt")
        testJob = scope.launch { PlaybackTestRunner(playback, youTubePlayback, results).run(runs) }
    }

    /**
     * P2-2: resolves each test video once with Android VR, one after another with a pause between, and
     * logs whether the hardware decoder accepts each video format's exact size and frame rate.
     */
    private fun probeTestList(videos: List<Pair<String, String>>) = scope.launch(Dispatchers.IO) {
        val tag = QuestLog.tag("Codec")
        val resolver = AndroidVrResolver(innerTube)
        for ((id, label) in videos) {
            try {
                val streams = resolver.resolve(id)
                val formats = streams.video.distinctBy { listOf(it.codec, it.width, it.height, it.fps, it.isHdr) }
                if (formats.isEmpty()) Log.i(tag, "probe $label: no adaptive video formats (live uses its manifest)")
                for (f in formats.sortedWith(compareBy({ it.codec }, { it.height }, { it.fps }))) {
                    val codec = f.codec ?: continue
                    val fps = (f.fps ?: 30).toDouble()
                    val ok = CodecProbe.accepts(codec, f.width ?: 0, f.height ?: 0, fps)
                    Log.i(
                        tag,
                        "probe $label: $codec ${f.width}x${f.height}@${f.fps}${if (f.isHdr) " HDR" else ""} " +
                            "${if (ok) "accepted" else "REFUSED"} by ${CodecProbe.decoderFor(codec)?.name ?: "no hardware decoder"}",
                    )
                }
            } catch (e: StreamException) {
                Log.i(tag, "probe $label: ${e.failure}")
            }
            delay(2000)
        }
        Log.i(tag, "probe done")
    }

    /** The Settings page: on its own while browsing, and over the playing video while watching (issue #30). */
    @androidx.compose.runtime.Composable
    private fun SettingsPage(overVideo: Boolean) = SettingsScreen(
        curved = curvedSetting.value,
        onCurved = ::setCurved,
        autoplay = autoplaySetting.value,
        onAutoplay = ::setAutoplay,
        onResetScreen = { motion?.reset() },
        floor = floorAdjustSetting.value,
        onFloor = ::setFloorAdjust,
        topWithTransport = topWithTransportSetting.value,
        onTopWithTransport = ::setTopWithTransport,
        environments = com.questtube.scene.EnvironmentCatalog.offered(BuildConfig.DEBUG),
        environment = environmentSetting.value,
        onEnvironment = ::setEnvironment,
        environmentDim = environmentDimSetting.value,
        onEnvironmentDim = ::setEnvironmentDim,
        screenTilt = screenTiltSetting.value,
        onScreenTilt = ::setScreenTilt,
        hideControllers = hideControllersSetting.value,
        onHideControllers = ::setHideControllers,
        blendMode = blendModeSetting.value,
        onBlendMode = ::setBlendMode,
        blendAmount = blendAmountSetting.value,
        onBlendAmount = ::setBlendAmount,
        onBlendDone = ::saveBlendAmount,
        overVideo = overVideo,
    )

    /** The account page (P7-0), on its own or over a playing video (issue #43). */
    @androidx.compose.runtime.Composable
    private fun AccountPage(overVideo: Boolean) {
        // Coming to the account page never finds a half-finished sign-out.
        LaunchedEffect(Unit) { confirmingSignOut.value = false }
        LaunchedEffect(Unit) { refreshAccounts() }
        AccountScreen(
            accountHandle = activeHandle.value,
            otherAccounts = savedAccounts.value.map { it.id to it.handle },
            onSwitchAccount = { account.switchTo(it) },
            onAddAccount = { store.dispatch(Intent.AddAccount) },
            confirmingSignOut = confirmingSignOut,
            onSignOut = { store.dispatch(Intent.SignOut) },
            onDiagnostics = { store.dispatch(Intent.Navigate(Page.Diagnostics)) },
            version = "v${BuildConfig.VERSION_NAME}" + if (BuildConfig.DEBUG) " debug" else "",
            overVideo = overVideo,
        )
    }

    /**
     * One page on the screen, browsing or over a playing video (issue #47): the same page either way. Over a
     * showing video ([overVideo]) Settings and Account are see-through round their cards; any other page gets
     * a black scrim, [com.questtube.ui.Qt.BROWSE_OVER_VIDEO_DIM] to the eye, and the video shows through it.
     */
    @androidx.compose.runtime.Composable
    private fun PageContent(page: Page, overVideo: Boolean) {
        if (page == Page.Account) return AccountPage(overVideo)
        if (page == Page.Settings) return SettingsPage(overVideo)
        val scrim = if (overVideo) androidx.compose.ui.graphics.Color.Black.copy(alpha = com.questtube.ui.Qt.overVideoAlpha(com.questtube.ui.Qt.BROWSE_OVER_VIDEO_DIM))
            else androidx.compose.ui.graphics.Color.Transparent
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(scrim)) {
          androidx.compose.runtime.CompositionLocalProvider(
              com.questtube.ui.LocalPageBackground provides if (overVideo) androidx.compose.ui.graphics.Color.Transparent else com.questtube.ui.Qt.Background,
          ) {
            if (page == Page.Network) {
                // Phase 10: the first visit in a run of the app searches the network once.
                LaunchedEffect(Unit) { lan.open() }
                val servers by lan.state.collectAsState()
                com.questtube.ui.NetworkPage(
                    state = servers,
                    listState = lanList,
                    address = lanAddress,
                    onScan = { lan.scan() },
                    onOpen = { store.dispatch(Intent.Navigate(lan.root(it))) },
                    onForget = { lan.forget(it.id) },
                    onAdd = { lan.add(it) },
                )
            } else if (page == Page.Diagnostics) {
                // The resolvers' state is read on arrival and again after each check run.
                LaunchedEffect(diagnosticsRunning.value) { refreshResolverHealth() }
                DiagnosticsScreen(
                    inUse = resolver.lastUsed,
                    resolvers = resolverHealth.value,
                    checks = diagnosticsLines,
                    running = diagnosticsRunning.value,
                    summary = diagnosticsSummary.value,
                    onRun = ::runDiagnostics,
                )
            } else if (page is Page.Search) {
                // Coming to a search page shows its query in the bar (back from a result, or a new search).
                LaunchedEffect(page) { searchText.value = page.query }
                androidx.compose.runtime.key(page.query) {
                    SearchPage(
                        query = page.query,
                        text = searchText,
                        suggest = feeds::suggestions,
                        onSubmit = { q -> if (q != page.query) store.dispatch(Intent.Navigate(Page.Search(q, page.filters))) },
                        filters = page.filters,
                        onFilters = { f -> refineSearch(page, f) },
                    ) { filterBar -> sourceFor(page)?.let { GridPage(page, it, filterBar) } }
                }
            } else sourceFor(page)?.let { src -> GridPage(page, src) }
                ?: PlaceholderList(page.toString(), screenList)
          }
        }
    }

    /**
     * [value], and for as long as the screen's page takes to fade out, what it last was after it goes null:
     * what was drawn over the video stays drawn while it fades.
     */
    @androidx.compose.runtime.Composable
    private fun <T : Any> heldWhileFading(value: T?): T? {
        val last = androidx.compose.runtime.remember { arrayOfNulls<Any>(1) }
        val expired = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        if (value != null) last[0] = value
        LaunchedEffect(value == null) {
            if (value == null) { delay(com.questtube.screen.PanelFade.OUT_MS + 80L); expired.value = true } else expired.value = false
        }
        @Suppress("UNCHECKED_CAST")
        return value ?: (last[0] as T?).takeIf { !expired.value }
    }

    private fun screenRegistration(): ComposeViewPanelRegistration {
        return ComposeViewPanelRegistration(
            registrationId = R.id.screen_panel,
            composeViewCreator = { _, context ->
                ComposeView(context).apply {
                    setContent {
                      val s by store.state.collectAsState()
                      val watching = s as? AppState.Watching
                      // The picture is on the screen: the same test the layout uses to show the video's panel.
                      val showing by androidx.compose.runtime.produceState(false, watching?.overlay, sleepDialog.value) {
                          while (true) { value = playback.firstFrameShown && playbackProblem.value == null; delay(100) }
                      }
                      // What is drawn over the video (Settings, issue #30; the sleep timer's dialog, issue #29)
                      // stays drawn while the page fades out after it is closed.
                      val overlay = heldWhileFading(watching?.overlay)
                      val dialogHeld = heldWhileFading(if (sleepDialog.value) Unit else null) != null
                      val dialogUp = s !is AppState.SignedOut &&
                          (sleepDialog.value || (dialogHeld && watching != null && watching.overlay == null && showing))
                      // Over a showing video the page is see-through round its cards, so the video plays on behind.
                      val overVideo = watching != null && showing && (overlay != null || dialogUp)
                      FadePanel(PanelId.SCREEN_UI, if (overVideo) androidx.compose.ui.graphics.Color.Transparent else com.questtube.ui.Qt.Background) {
                      // A new account in use rebuilds the pages, so none keeps the last account's feed (P7-0).
                      androidx.compose.runtime.key(accountEpoch.value) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                        // A page change fades the new page in; the same page over time (a feed loading) does not.
                        FadeInOnChange(when (val c = s) { is AppState.Browsing -> c.page; is AppState.Watching -> overlay ?: "watching"; else -> "signed-out" }) {
                        when (val st = s) {
                            is AppState.SignedOut -> SignInScreen(
                                st,
                                onOpenBrowser = ::openInBrowser,
                                onRetry = { account.beginSignIn() },
                                savedAccounts = savedAccounts.value.map { it.id to it.handle },
                                onUseSaved = { account.switchTo(it) },
                            )
                            is AppState.Browsing -> PageContent(st.page, overVideo = false)
                            // Issues #30, #43, #47: a page over the video, which plays on behind it.
                            is AppState.Watching -> if (overlay != null) {
                                PageContent(overlay, overVideo = showing)
                            } else if (!overVideo) {
                                // This page stays composed behind the playing video. Its spinner turns only until
                                // the first frame shows, so it costs nothing during playback (issue #12).
                                val playing by androidx.compose.runtime.produceState(false) {
                                    while (true) { value = playback.firstFrameShown; delay(200) }
                                }
                                PlaceholderScreen(
                                    playbackProblem.value,
                                    waiting = resuming.value?.let { r -> resumingNote(r) },
                                    onWaitNow = resuming.value?.let { { resumeNow() } },
                                    spinning = !playing,
                                    onRetry = { playbackProblem.value = null; problemRetry() },
                                    onNext = if (problemOffersNext && hasNext()) ::playNextAfterProblem else null,
                                    retryLabel = problemRetryLabel.value,
                                )
                            }
                        }
                        }
                        // Issue #29: the sleep timer's dialog, over whatever the screen shows.
                        if (dialogUp) {
                            com.questtube.ui.SleepTimerDialog(
                                minutes = sleepDraft.intValue,
                                onMinutes = { sleepDraft.intValue = it },
                                timer = sleepTimer.value,
                                onStart = { startSleepTimer(sleepDraft.intValue) },
                                onCancel = ::cancelSleepTimer,
                                onClose = ::closeSleepDialog,
                                overVideo = overVideo,
                            )
                        }
                        }
                      }
                      }
                    }
                }
            },
            settingsCreator = {
                val ui = UIPanelSettings(
                    shape = uiScreenShape(),
                    display = DpPerMeterDisplayOptions(),
                    // Transparent, so the page can fade over the video; the page paints Qt.Background itself.
                    style = PanelStyleOptions(),
                )
                // The floor glows from the page while browsing (P6-4), so its texture gets mips like the video's.
                object : com.meta.spatial.toolkit.PanelSettings {
                    override fun toPanelConfigOptions() = ui.toPanelConfigOptions().apply { mips = GLOW_MIPS }
                }
            },
        )
    }

    companion object {
        /** UI panels use a higher layer zIndex so they draw in front of the video. */
        const val VIDEO_Z_INDEX = -1
        /** How long a seek made with the menus hidden shows the transport bar. */
        const val SEEK_READOUT_MS = 1500L
        /** Least time between two skips on a Short: a double push or a bounce must not skip twice. */
        const val SKIP_GUARD_MS = 250L
        /** P8-1: how long playback waits for the TV player answer before playing flat without it. */
        const val PLAYER_INFO_TIMEOUT_MS = 5_000L
        /** The UI panels' layer order: above the VR180 shape at [com.questtube.scene.ImmersiveVideo.Z_INDEX] (P8-3). */
        const val UI_Z_INDEX = 2
        /** Mip levels on the readable picture: enough to reach about one pixel from 4K. */
        const val GLOW_MIPS = 12
        /** The Settings sliders' full range: floor light pool and reflection scales (P6-3). */
        const val FLOOR_LIGHT_MAX = 0.2f
        const val FLOOR_REFLECTION_MAX = 1.5f
        /** The Watch later page's pager key, `library(Feed.WATCH_LATER, …)`. */
        const val WATCH_LATER_KEY = "watch_later"
        /** The Shorts run's pager (issue #25). */
        const val SHORTS_KEY = "shorts"

        /** Public Media3 test media, from the Media3 demo app's sample list. */
        const val TEST_STREAM = "https://storage.googleapis.com/exoplayer-test-media-1/mp4/frame-counter-one-hour.mp4"
    }
}
