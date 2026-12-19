package com.questtube.ui

import com.questtube.youtube.feeds.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Test

class TileTextTest {
    @Test
    fun agesAreCompact() {
        assertEquals("5m", TileText.shortAge("5 minutes ago"))
        assertEquals("1h", TileText.shortAge("1 hour ago"))
        assertEquals("1d", TileText.shortAge("1 day ago"))
        assertEquals("1w", TileText.shortAge("1 week ago"))
        assertEquals("3mo", TileText.shortAge("3 months ago"))
        assertEquals("4y", TileText.shortAge("4 years ago"))
        assertEquals("30s", TileText.shortAge("30 seconds ago"))
    }

    @Test
    fun streamedAndPremieredTextReadsAsAnAge() {
        assertEquals("2w", TileText.shortAge("Streamed 2 weeks ago"))
        assertEquals("3d", TileText.shortAge("Premiered 3 days ago"))
    }

    @Test
    fun textItCannotReadIsKept() {
        assertEquals("Premieres tomorrow", TileText.shortAge("Premieres tomorrow"))
    }

    @Test
    fun metaJoinsViewsAndAgeAndToleratesMissingParts() {
        fun v(views: String?, published: String?) = VideoItem("id", "t", null, null, views, published, null)
        assertEquals("55K views · 5h", TileText.meta(v("55K views", "5 hours ago")))
        assertEquals("55K views", TileText.meta(v("55K views", null)))
        assertEquals("5h", TileText.meta(v(null, "5 hours ago")))
        assertEquals("", TileText.meta(v(null, null)))
    }
}
