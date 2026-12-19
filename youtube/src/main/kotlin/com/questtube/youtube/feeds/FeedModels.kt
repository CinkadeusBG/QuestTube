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
) : FeedItem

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
