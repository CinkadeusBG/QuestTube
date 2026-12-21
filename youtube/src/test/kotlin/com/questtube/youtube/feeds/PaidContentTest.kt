package com.questtube.youtube.feeds

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Films and shows to buy or rent are never listed. Shapes trimmed from the TV `search` and `next` responses of
 * 21 Dec 2026. IDs and titles are invented.
 */
class PaidContentTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private fun badge(style: String, label: String) =
        """{"lineItemRenderer":{"badge":{"metadataBadgeRenderer":{"style":"$style","label":"$label"}}}}"""

    /** A film as Up next and Home list it: an ordinary video tile, with a commerce badge on its second line. */
    private fun tile(id: String, vararg badges: String) = json(
        """{"contentType":"TILE_CONTENT_TYPE_VIDEO","contentId":"$id",
            "header":{"tileHeaderRenderer":{"thumbnail":{"thumbnails":[{"url":"https://img/$id","width":640}]},
              "thumbnailOverlays":[{"thumbnailOverlayTimeStatusRenderer":{"text":{"simpleText":"1:41:09"}}}]}},
            "metadata":{"tileMetadataRenderer":{"title":{"simpleText":"T $id"},"lines":[
              {"lineRenderer":{"items":[{"lineItemRenderer":{"text":{"simpleText":"Comedy • 2003"}}}]}},
              {"lineRenderer":{"items":[${badges.joinToString(",")}]}}]}},
            "onSelectCommand":{"watchEndpoint":{"videoId":"$id"}}}"""
    )

    @Test
    fun aFilmToBuyOrRentIsLeftOut() {
        assertNull(TvFeedParser.tile(tile("ppppppppp01", badge("BADGE_STYLE_TYPE_YPC", "Buy or rent"), badge("BADGE_STYLE_TYPE_MEDIA", "PG-13"))))
        assertNull(TvFeedParser.tile(tile("ppppppppp02", badge("BADGE_STYLE_TYPE_YPC", "Buy"))))
        assertNull(TvFeedParser.tile(tile("ppppppppp03", badge("BADGE_STYLE_TYPE_YPC", "Rent"))))
        assertNull("a paid channel's trial is a purchase too", TvFeedParser.tile(tile("ppppppppp04", badge("BADGE_STYLE_TYPE_YPC", "Try now"))))
    }

    @Test
    fun aCommerceBadgeWithWordsNotSeenBeforeIsTakenAsPaid() {
        assertNull(TvFeedParser.tile(tile("ppppppppp05", badge("BADGE_STYLE_TYPE_YPC", "Pre-order"))))
    }

    @Test
    fun aFilmThatIsFreeWithAdsStays() {
        val free = TvFeedParser.tile(tile("fffffffff01", badge("BADGE_STYLE_TYPE_YPC", "Free with ads"), badge("BADGE_STYLE_TYPE_MEDIA", "PG-13")))
        assertEquals("fffffffff01", (free as VideoItem).id)
        assertEquals("1:41:09", free.duration)
    }

    @Test
    fun otherBadgesAreNotCommerce() {
        val plain = TvFeedParser.tile(tile("vvvvvvvvv01", badge("BADGE_STYLE_TYPE_SIMPLE", "4K"), badge("BADGE_STYLE_TYPE_SIMPLE", "New")))
        assertEquals("vvvvvvvvv01", (plain as VideoItem).id)
        // The words alone do not hide a video: a channel can call its own video anything.
        val named = TvFeedParser.tile(tile("vvvvvvvvv02", badge("BADGE_STYLE_TYPE_SIMPLE", "Buy or rent")))
        assertEquals("vvvvvvvvv02", (named as VideoItem).id)
    }

    /** A film among search results: a poster tile, whose words sit in an overlay of its header. */
    @Test
    fun aFilmsPosterTileIsLeftOut() {
        val poster = json(
            """{"contentType":"TILE_CONTENT_TYPE_VIDEO","contentId":"ppppppppp06",
                "header":{"tileHeaderRenderer":{"thumbnailOverlays":[{"tileMetadataRenderer":{"title":{"simpleText":"A film"},"lines":[
                  {"lineRenderer":{"items":[${badge("BADGE_STYLE_TYPE_YPC", "Buy or rent")}]}}]}}]}},
                "onSelectCommand":{"browseEndpoint":{"browseId":"MVppppppppp06"}}}"""
        )
        assertNull(TvFeedParser.tile(poster))
    }

    private fun lockup(id: String, type: String, commerce: String?): kotlinx.serialization.json.JsonObject {
        val badgeRow = if (commerce == null) "" else
            """,{"badges":[{"badgeViewModel":{"badgeText":"$commerce","badgeStyle":"BADGE_COMMERCE"}},{"badgeViewModel":{"badgeText":"PG-13","badgeStyle":"BADGE_MEDIA"}}]}"""
        return json(
            """{"contentType":"$type","contentId":"$id",
                "contentImage":{"thumbnailViewModel":{"image":{"sources":[{"url":"https://img/$id","width":640}]}}},
                "metadata":{"lockupMetadataViewModel":{"title":{"content":"T $id"},
                  "metadata":{"contentMetadataViewModel":{"metadataRows":[{"metadataParts":[{"text":{"content":"Ch"}}]}$badgeRow]}}}}}"""
        )
    }

    @Test
    fun aSearchResultToBuyOrRentIsLeftOut() {
        assertNull(LockupParser.lockup(lockup("ppppppppp07", "LOCKUP_CONTENT_TYPE_MOVIE", "Buy or rent")))
        // Even if YouTube lists one as an ordinary video.
        assertNull(LockupParser.lockup(lockup("ppppppppp08", "LOCKUP_CONTENT_TYPE_VIDEO", "Buy or rent")))
        assertEquals("fffffffff02", (LockupParser.lockup(lockup("fffffffff02", "LOCKUP_CONTENT_TYPE_VIDEO", "Free with ads")) as VideoItem).id)
        assertEquals("vvvvvvvvv03", (LockupParser.lockup(lockup("vvvvvvvvv03", "LOCKUP_CONTENT_TYPE_VIDEO", null)) as VideoItem).id)
    }
}
