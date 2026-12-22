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
    /**
     * How much of it this account has watched, 1 to 100, from the red bar YouTube draws on the tile
     * (issue #37). Null when the tile has no bar: not watched, or YouTube does not say.
     */
    val watchedPercent: Int? = null,
    /**
     * Where YouTube would start the video for this account, in seconds: the tile's own `watchEndpoint`
     * `startTimeSeconds`, the point the red bar shows. Null when it says nothing: not started, or watched to
     * the end, which YouTube starts over.
     */
    val resumeSeconds: Int? = null,
) : FeedItem

/**
 * A tile's watch progress as YouTube sends it (seen in captures of 17 and 18 Dec 2026): a `tileRenderer` has
 * `thumbnailOverlayResumePlaybackRenderer.percentDurationWatched` among its header's overlays, a search
 * `lockupViewModel` has `thumbnailOverlayProgressBarViewModel.startPercent` in its image's bottom overlay.
 * Both are whole numbers up to 100.
 */
internal object WatchedPercent {
    /**
     * A tile's resume point from its watch endpoint (seen in TV `browse` and `search` captures, 17 to 22 Dec
     * 2026): `startTimeSeconds`, a whole number, present exactly on the tiles whose bar is short of 100%, and
     * matching the bar (a 42% bar on a 596 s video starts at 255 s). Zero or less says nothing.
     */
    fun resumeSeconds(watchEndpoint: kotlinx.serialization.json.JsonObject?): Int? =
        number(watchEndpoint, "startTimeSeconds")?.toInt()?.takeIf { it > 0 }

    fun of(tileOrImage: kotlinx.serialization.json.JsonObject?): Int? {
        tileOrImage ?: return null
        return com.questtube.youtube.innertube.JsonTree.objects(tileOrImage).firstNotNullOfOrNull { o ->
            number(o["thumbnailOverlayResumePlaybackRenderer"], "percentDurationWatched")
                ?: number(o["thumbnailOverlayProgressBarViewModel"], "startPercent")
        }?.let { Math.round(it).coerceIn(0, 100) }?.takeIf { it > 0 }
    }

    private fun number(holder: kotlinx.serialization.json.JsonElement?, key: String): Float? =
        ((holder as? kotlinx.serialization.json.JsonObject)?.get(key) as? kotlinx.serialization.json.JsonPrimitive)?.content?.toFloatOrNull()
}

/**
 * Films and shows from YouTube's shop. YouTube marks every one with a commerce badge (seen 21 Dec 2026 in TV
 * `search` and `next` responses): a `tileRenderer` carries a `metadataBadgeRenderer` of style
 * `BADGE_STYLE_TYPE_YPC`, a `lockupViewModel` a `badgeViewModel` of style `BADGE_COMMERCE`. The badge's words
 * say the terms: "Buy or rent", "Buy", "Try now" (a paid channel's trial), or "Free with ads".
 *
 * The owner never wants to be offered something to pay for, so an item with the badge is left out of every
 * list unless its words are known to mean free. A wording not seen before is treated as paid.
 */
internal object PaidContent {
    private val FREE = setOf("free with ads", "free")

    fun isPaid(tileOrLockup: kotlinx.serialization.json.JsonObject): Boolean =
        com.questtube.youtube.innertube.JsonTree.objects(tileOrLockup).any { o ->
            paid(o["metadataBadgeRenderer"], "style", "BADGE_STYLE_TYPE_YPC", "label") ||
                paid(o["badgeViewModel"], "badgeStyle", "BADGE_COMMERCE", "badgeText")
        }

    private fun paid(badge: kotlinx.serialization.json.JsonElement?, styleKey: String, commerce: String, wordsKey: String): Boolean {
        val b = badge as? kotlinx.serialization.json.JsonObject ?: return false
        if ((b[styleKey] as? kotlinx.serialization.json.JsonPrimitive)?.content != commerce) return false
        val words = (b[wordsKey] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.lowercase()
        return words !in FREE
    }
}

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
