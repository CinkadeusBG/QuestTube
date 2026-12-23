package com.questtube.state

/** A page in the browsing back stack. Pure data: panels render it, the reducer moves between them. */
sealed interface Page {
    data object Home : Page
    data object Subscriptions : Page
    data object WatchLater : Page
    data object History : Page
    data object Liked : Page
    data object Playlists : Page
    /** The channels you subscribe to (issue #13). Not [Channel], one channel's own page. */
    data object Channels : Page
    /**
     * Shorts (issue #25): arriving from the left menu starts a fresh run and plays its first Short at once;
     * Back from it finds this page as a grid of the run, where picking one plays on from there.
     */
    data object Shorts : Page
    data class Playlist(val id: String) : Page
    data class Channel(val id: String) : Page
    /**
     * Search results for [query], ordered and narrowed by [filters] (issue #36). A blank query is the search
     * page before anything is searched for; it still holds the filters the next search will use.
     */
    data class Search(val query: String, val filters: com.questtube.youtube.feeds.SearchFilters = com.questtube.youtube.feeds.SearchFilters.NONE) : Page
    data object Settings : Page
    /** Who is signed in, switching, signing out, help (split from Settings, 19 Dec 2026). */
    data object Account : Page
    /** Resolver health and the read-only checks (P7-2), from Settings. */
    data object Diagnostics : Page
    /** The media servers on the local network (Phase 10, `planning/08-dlna.md`). */
    data object Network : Page
    /**
     * A folder on a media server: [serverId] is the server's own id, [folderId] the folder's id on it (the
     * server's text, which may be a whole file path), [title] what to call the page.
     */
    data class NetworkFolder(val serverId: String, val folderId: String, val title: String) : Page {
        /** The key of this folder's list. A hash: the folder's name and path never reach the log through it. */
        val key: String get() = LanKeys.of(serverId, folderId)
        override fun toString() = "NetworkFolder($key)"
    }
}

/**
 * One page in the back stack. Where its list was scrolled to is not kept here: each page's grid state
 * (item and offset) lives with the page's pager in the activity while signed in, so Back finds it (P4-6).
 */
data class PageEntry(val page: Page)

/** The whole app state (`03-architecture.md` section 8). */
sealed interface AppState {
    /** Not signed in. [code] is the device code to show, once the sign-in flow has one; [error] why the last attempt failed. */
    data class SignedOut(val code: DeviceCode? = null, val error: String? = null) : AppState

    data class Browsing(val stack: List<PageEntry>) : AppState {
        init { require(stack.isNotEmpty()) { "the back stack is never empty" } }
        val page: Page get() = stack.last().page
    }

    /**
     * A video on the screen. [stack] is the browsing stack left behind, kept for the way back. It is a
     * YouTube video, [videoId], unless [lan] is set: then it is a file from a media server, and [videoId] is
     * that file's key, which is never sent to YouTube.
     */
    data class Watching(
        val videoId: String,
        val positionMs: Long = 0,
        val menusVisible: Boolean = false,
        val immersive: Boolean = false,
        val stack: List<PageEntry>,
        /**
         * The pages open over the playing video, which plays on behind them (issues #30, #43, #47): a back
         * stack of its own, the last one on show. Empty: just the video. Settings, Account and every browsing
         * page open here; B and Back step back through them and, from the first, return to the video. Only the
         * top bar's Home and holding B stop the video.
         */
        val over: List<PageEntry> = emptyList(),
        /** The file from a media server being played (Phase 10); null for a YouTube video. */
        val lan: LanVideo? = null,
    ) : AppState {
        init {
            require((lan != null) == LanKeys.isLan(videoId)) { "a LAN key and a LAN video go together" }
            require(lan == null || lan.key == videoId) { "the id is the LAN video's key" }
        }

        /** The page on show over the video, if any. */
        val overlay: Page? get() = over.lastOrNull()?.page
    }

    companion object {
        val INITIAL: AppState = SignedOut()
        val HOME = listOf(PageEntry(Page.Home))
    }
}

data class DeviceCode(val verificationUrl: String, val userCode: String)

/** Everything that can change the state. Controller input, panels, the network and debug commands all send these. */
sealed interface Intent {
    // Sign-in
    data class CodeIssued(val code: DeviceCode) : Intent
    /** Signed in: the code was approved, or a stored account was found at launch. */
    data object CodeApproved : Intent
    data class SignInFailed(val message: String) : Intent
    data object SignOut : Intent
    /** The token was refused for good (revoked or expired refresh). */
    data object TokenRejected : Intent
    /** Settings' "Add another account" (P7-0): the account in use is kept, and the sign-in screen asks for a code. */
    data object AddAccount : Intent
    /** Another saved account is now the one in use (P7-0): start again from its Home page. */
    data object AccountSwitched : Intent

    // Browsing
    data class Navigate(val page: Page) : Intent
    /**
     * The search page's filters changed (issue #36). The search page on show is replaced by [page], so Back
     * leaves the search and does not step back through every filter tried. Ignored on any other page.
     */
    data class Refine(val page: Page.Search) : Intent
    /** The top bar's Home button: back to a stack holding only Home. */
    data object GoHome : Intent
    /**
     * Play [videoId]. [fromPage] is true for a tile picked on a page (issue #47): over a video, that page
     * becomes the way back. Up next, autoplay and skips leave it false, and the pages over the video stay.
     */
    data class SelectVideo(val videoId: String, val fromPage: Boolean = false) : Intent
    data class SelectChannel(val channelId: String) : Intent
    /** A video file on a media server was picked (Phase 10). [fromPage] as for [SelectVideo]. */
    data class SelectLan(val video: LanVideo, val fromPage: Boolean = false) : Intent
    /** The top bar's "Back to video" (issue #47): close every page over the video at once. */
    data object ReturnToVideo : Intent

    // Buttons, by meaning rather than by key code (section 7)
    /** B released after a short press. Browsing: back. Watching: show or hide the menus. */
    data object PressB : Intent
    /** B held for half a second (D7 default). Watching: stop and return to browsing. */
    data object HoldB : Intent
    /** The top bar's Back button. */
    data object Back : Intent

    // Playback
    data class PositionChanged(val positionMs: Long) : Intent
}
