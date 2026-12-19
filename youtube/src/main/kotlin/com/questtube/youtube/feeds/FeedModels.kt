package com.questtube.youtube.feeds

/** One entry in a feed, a playlist or a search. Display fields are YouTube's own English strings. */
sealed interface FeedItem {
    val id: String
    val title: String
    val thumbnailUrl: String?
}

data class VideoItem(
    override val id: String,
    override val title: String,
    val channel: String?,
    /** "8:29", "1:02:03". Null for live and when the tile has none. */
    val duration: String?,
    val views: String?,
    /** "1 day ago", "Streamed 2 weeks ago". */
    val published: String?,
    override val thumbnailUrl: String?,
    val isLive: Boolean = false,
    /** Set when the video is opened from a playlist, so playback can continue through it. */
    val playlistId: String? = null,
    /** From the tile's "VR180" or "360°" badge (P8-1). */
    val immersive: com.questtube.youtube.streams.ProjectionShape = com.questtube.youtube.streams.ProjectionShape.FLAT,
    /** How to tell YouTube to show less of this (issues #20, #21). Null when the tile offers nothing. */
    val feedback: TileFeedback? = null,
) : FeedItem

/**
 * Where a tile's "Not interested" and "Don't recommend channel" are. Both are the `feedback` call with an
 * opaque token YouTube mints per video and per action, so they cannot be built from the video ID. The TV
 * client gives them one of two ways (captures of 17 Dec 2026): most feeds carry the menu inline in the
 * tile's long-press `showMenuCommand`; Home's tiles mostly carry only a `showEngagementPanelEndpoint`
 * tagged `PAcontext_menu`, whose params fetch the menu with `get_panel`.
 */
sealed interface TileFeedback {
    /** The tokens themselves. Either may be missing. Not printed: they are long and say nothing. */
    data class Tokens(val notInterested: String?, val dontRecommendChannel: String?) : TileFeedback {
        val isEmpty: Boolean get() = notInterested == null && dontRecommendChannel == null
        override fun toString() = "Tokens(notInterested=${notInterested != null}, dontRecommendChannel=${dontRecommendChannel != null})"
    }

    /** The menu is fetched on demand: `get_panel` with these params. */
    data class Panel(val params: String) : TileFeedback {
        override fun toString() = "Panel"
    }
}

data class PlaylistItem(
    /** Without the `VL` browse prefix: `PL…`, `WL`, `LL`. */
    override val id: String,
    override val title: String,
    /** "Private", the owner's name, or similar. */
    val subtitle: String?,
    /** "3 videos". */
    val videoCount: String?,
    override val thumbnailUrl: String?,
) : FeedItem

data class ChannelItem(
    /** `UC…` */
    override val id: String,
    override val title: String,
    val subtitle: String?,
    override val thumbnailUrl: String?,
) : FeedItem

/** One page of a feed. [continuation] fetches the next page; null on the last one. */
data class FeedPage(
    val items: List<FeedItem>,
    val continuation: String?,
    /** Page heading when the response carries one ("History", a playlist's name). */
    val title: String? = null,
)

/** Which feed to read. */
enum class Feed(val browseId: String) {
    HOME("FEwhat_to_watch"),
    SUBSCRIPTIONS("FEsubscriptions"),
    HISTORY("FEhistory"),
    WATCH_LATER("VLWL"),
    LIKED("VLLL"),
    /** The playlists you created and the ones you saved. */
    PLAYLISTS("FEplaylist_aggregation"),
    /** The channels you subscribe to, as channel tiles with avatar, handle and subscriber count. */
    CHANNELS("FEchannels"),
}
