package com.questtube.youtube.feeds

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Issue #37: how much of a video the account has watched, read from the tile. Shapes trimmed from the TV
 * `browse` (History, Watch later, Subscriptions), `next` and `search` captures of 17 and 18 Dec 2026. IDs and
 * titles are invented.
 */
class WatchedPercentTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private fun tile(id: String, overlays: String, endpoint: String = "") = json(
        """{"contentType":"TILE_CONTENT_TYPE_VIDEO","contentId":"$id",
            "header":{"tileHeaderRenderer":{"thumbnail":{"thumbnails":[{"url":"https://img/$id","width":640}]},
              "thumbnailOverlays":[{"thumbnailOverlayTimeStatusRenderer":{"text":{"simpleText":"12:34"}}}$overlays]}},
            "metadata":{"tileMetadataRenderer":{"title":{"simpleText":"T $id"}}},
            "onSelectCommand":{"watchEndpoint":{"videoId":"$id"$endpoint}}}"""
    )

    @Test
    fun aPartWatchedTileSaysWhereToResume() {
        val part = TvFeedParser.tile(tile("vvvvvvvvvv1", resume("42"), ""","startTimeSeconds":255""")) as VideoItem
        assertEquals(42, part.watchedPercent)
        assertEquals(255, part.resumeSeconds)
        // Watched to the end: the bar is full and YouTube sends no start, so it plays from the beginning.
        assertNull((TvFeedParser.tile(tile("vvvvvvvvvv2", resume("100"))) as VideoItem).resumeSeconds)
        assertNull((TvFeedParser.tile(tile("vvvvvvvvvv3", "")) as VideoItem).resumeSeconds)
        assertNull("a start of nothing is the beginning", (TvFeedParser.tile(tile("vvvvvvvvvv4", "", ""","startTimeSeconds":0""")) as VideoItem).resumeSeconds)
    }

    private fun resume(percent: String) = """,{"thumbnailOverlayResumePlaybackRenderer":{"percentDurationWatched":$percent}}"""

    @Test
    fun aTilesResumeBarIsItsWatchedPercent() {
        assertEquals(83, (TvFeedParser.tile(tile("vvvvvvvvvv1", resume("83"))) as VideoItem).watchedPercent)
        assertEquals(100, (TvFeedParser.tile(tile("vvvvvvvvvv2", resume("100"))) as VideoItem).watchedPercent)
        // Tolerant of the number arriving as text or with a fraction.
        assertEquals(42, (TvFeedParser.tile(tile("vvvvvvvvvv3", resume("\"42\""))) as VideoItem).watchedPercent)
        assertEquals(8, (TvFeedParser.tile(tile("vvvvvvvvvv4", resume("7.6"))) as VideoItem).watchedPercent)
    }

    @Test
    fun aTileWithoutTheBarSaysNothing() {
        val plain = TvFeedParser.tile(tile("vvvvvvvvvv1", "")) as VideoItem
        assertNull(plain.watchedPercent)
        assertEquals("the duration overlay is still read", "12:34", plain.duration)
        assertNull("a bar of nothing is no bar", (TvFeedParser.tile(tile("vvvvvvvvvv2", resume("0"))) as VideoItem).watchedPercent)
        assertEquals("never more than all of it", 100, (TvFeedParser.tile(tile("vvvvvvvvvv3", resume("140"))) as VideoItem).watchedPercent)
    }

    private fun lockup(id: String, bottom: String, start: Int? = null) = json(
        """{"contentType":"LOCKUP_CONTENT_TYPE_VIDEO","contentId":"$id",
            ${start?.let { s -> """"rendererContext":{"commandContext":{"onTap":{"innertubeCommand":{"watchEndpoint":{"videoId":"$id","startTimeSeconds":$s}}}}},""" } ?: ""}
            "contentImage":{"thumbnailViewModel":{"image":{"sources":[{"url":"https://img/$id","width":640}]},
              "overlays":[{"thumbnailBottomOverlayViewModel":{$bottom
                "badges":[{"thumbnailBadgeViewModel":{"text":"3:34","badgeStyle":"THUMBNAIL_OVERLAY_BADGE_STYLE_DEFAULT"}}]}}]}},
            "metadata":{"lockupMetadataViewModel":{"title":{"content":"T $id"},
              "metadata":{"contentMetadataViewModel":{"metadataRows":[{"metadataParts":[{"text":{"content":"Ch"}}]}]}}}}}"""
    )

    @Test
    fun aSearchResultsProgressBarIsItsWatchedPercent() {
        val watched = LockupParser.lockup(lockup("rrrrrrrrrr1", """"progressBar":{"thumbnailOverlayProgressBarViewModel":{"startPercent":100}},""")) as VideoItem
        assertEquals(100, watched.watchedPercent)
        assertEquals("3:34", watched.duration)
        val part = LockupParser.lockup(lockup("rrrrrrrrrr2", """"progressBar":{"thumbnailOverlayProgressBarViewModel":{"startPercent":37}},""")) as VideoItem
        assertEquals(37, part.watchedPercent)
        assertNull((LockupParser.lockup(lockup("rrrrrrrrrr3", "")) as VideoItem).watchedPercent)
    }

    @Test
    fun aSearchResultSaysWhereToResume() {
        assertEquals(329, (LockupParser.lockup(lockup("rrrrrrrrrr1", "", start = 329)) as VideoItem).resumeSeconds)
        assertNull((LockupParser.lockup(lockup("rrrrrrrrrr2", "")) as VideoItem).resumeSeconds)
    }
}
