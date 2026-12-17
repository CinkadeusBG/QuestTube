package com.questtube.youtube.feeds

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shapes trimmed from TV `browse` (channel) and `search` responses seen 17 Dec 2026. Names and IDs are invented. */
class ChannelSearchTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private fun lockup(type: String, id: String, rows: String, image: String = "", badges: String = "") =
        """{"lockupViewModel":{"contentType":"LOCKUP_CONTENT_TYPE_$type","contentId":"$id",
            "contentImage":{"thumbnailViewModel":{"image":{"sources":[{"url":"https://img/$id/s","width":88},{"url":"https://img/$id/l","width":640}]}$image,
              "overlays":[{"thumbnailBottomOverlayViewModel":{"badges":[$badges]}}]}},
            "metadata":{"lockupMetadataViewModel":{"title":{"content":"T $id"},"metadata":{"contentMetadataViewModel":{"metadataRows":$rows}}}}}}"""

    private fun parts(vararg row: List<String>) = row.joinToString(",", "[", "]") { r ->
        r.joinToString(",", """{"metadataParts":[""", "]}") { """{"text":{"content":"$it"}}""" }
    }

    @Test
    fun lockupVideoMusicChannelAndShortTypes() {
        val video = LockupParser.lockup(json(lockup("MUSIC", "vvvvvvvvvv1", parts(listOf("Artist"), listOf("1.8B views", "17 years ago")),
            badges = """{"thumbnailBadgeViewModel":{"text":"3:34","badgeStyle":"THUMBNAIL_OVERLAY_BADGE_STYLE_DEFAULT"}}"""))["lockupViewModel"]!!.jsonObject) as VideoItem
        assertEquals(VideoItem("vvvvvvvvvv1", "T vvvvvvvvvv1", "Artist", "3:34", "1.8B views", "17 years ago", "https://img/vvvvvvvvvv1/l"), video)

        val live = LockupParser.lockup(json(lockup("VIDEO", "livelive001", parts(listOf("Ch"), listOf("1.2K watching")),
            badges = """{"thumbnailBadgeViewModel":{"text":"LIVE","badgeStyle":"THUMBNAIL_OVERLAY_BADGE_STYLE_LIVE"}}"""))["lockupViewModel"]!!.jsonObject) as VideoItem
        assertTrue(live.isLive)
        assertNull(live.duration)

        val channel = LockupParser.lockup(json(lockup("CHANNEL", "UCzzzz", parts(listOf("@handle"), listOf("4.57M subscribers"))))["lockupViewModel"]!!.jsonObject) as ChannelItem
        assertEquals("@handle • 4.57M subscribers", channel.subtitle)

        assertNull(LockupParser.lockup(json(lockup("SHORT", "ssssssssss1", parts(listOf("x"))))["lockupViewModel"]!!.jsonObject))
    }

    @Test
    fun searchReadsOnlyTheResultsShelfAndItsToken() {
        val root = json(
            """{"contents":{"sectionListRenderer":{"contents":[
                {"shelfRenderer":{"content":{"horizontalListRenderer":{"items":[
                   {"adSlotRenderer":{"lockupViewModel":{"contentType":"LOCKUP_CONTENT_TYPE_VIDEO","contentId":"adadadadad1"}}},
                   ${lockup("VIDEO", "r1", parts(listOf("A")))},
                   ${lockup("CHANNEL", "UCr2", parts(listOf("@b")))},
                   ${lockup("SHORT", "r3", parts(listOf("C")))}],
                   "continuations":[{"nextContinuationData":{"continuation":"SEARCH_2"}}]}}}},
                {"chipCloudRenderer":{}},
                {"shelfRenderer":{"content":{"horizontalListRenderer":{"items":[${lockup("VIDEO", "watched1", parts(listOf("D")))}]}}}}
            ]}}}"""
        )
        val page = TvSearchParser.parse(root)
        assertEquals(listOf("r1", "UCr2"), page.items.map { it.id })
        assertEquals("SEARCH_2", page.continuation)
    }

    @Test
    fun searchAndShelfContinuationsReadAsAPage() {
        val root = json(
            """{"continuationContents":{"horizontalListContinuation":{
                "items":[${lockup("VIDEO", "p2a", parts(listOf("A")))}],
                "continuations":[{"nextContinuationData":{"continuation":"NEXT"}}]}}}"""
        )
        val page = TvSearchParser.parse(root)
        assertEquals(listOf("p2a"), page.items.map { it.id })
        assertEquals("NEXT", page.continuation)
    }

    private fun tile(id: String, type: String = "VIDEO") =
        """{"tileRenderer":{"contentType":"TILE_CONTENT_TYPE_$type","contentId":"$id","metadata":{"tileMetadataRenderer":{"title":{"simpleText":"T $id"}}},"onSelectCommand":{"watchEndpoint":{"videoId":"$id"}}}}"""

    private fun shelf(title: String, items: String, params: String? = null, token: String? = null) =
        """{"shelfRenderer":{
            ${if (params != null) """"endpoint":{"browseEndpoint":{"browseId":"UCchan","params":"$params"}},""" else ""}
            "headerRenderer":{"shelfHeaderRenderer":{"avatarLockup":{"avatarLockupRenderer":{"title":{"runs":[{"text":"$title"}]}}}}},
            "content":{"horizontalListRenderer":{"items":[$items]${if (token != null) ""","continuations":[{"nextContinuationData":{"continuation":"$token"}}]""" else ""}}}}}"""

    @Test
    fun channelHeaderShelvesAndUploads() {
        val root = json(
            """{"contents":{"tvBrowseRenderer":{"content":{"tvSurfaceContentRenderer":{
                "header":{"channelHeaderRenderer":{
                  "title":{"simpleText":"A Channel"},
                  "avatar":{"thumbnails":[{"url":"https://a/72","width":72},{"url":"https://a/176","width":176}]},
                  "backgroundImage":{"thumbnails":[{"url":"https://b/320","width":320},{"url":"https://b/1920","width":1920}]},
                  "subtitle":{"lineRenderer":{"items":[
                    {"lineItemRenderer":{"text":{"runs":[{"text":"@achannel"}]}}},
                    {"lineItemRenderer":{"text":{"simpleText":"•"}}},
                    {"lineItemRenderer":{"text":{"simpleText":"1.2M subscribers"}}}]}},
                  "buttons":[{"subscribeButtonRenderer":{"subscribed":false}}],
                  "selectableDescription":{"selectableTextRenderer":{"compactDescription":{"runs":[{"text":"About us."}]}}}}},
                "content":{"sectionListRenderer":{"contents":[
                  ${shelf("A playlist", tile("p1") + "," + tile("p2"))},
                  ${shelf("Shorts", tile("s1", "SHORTS"))},
                  ${shelf("Videos", tile("u1") + "," + tile("u2"), params = "EgZ2aWRlb3MYAyAAcADyBg0KCzoEIgIIBKIBAggB", token = "UPLOADS_2")}
                ]}}}}}}}"""
        )
        val c = TvChannelParser.parse("UCchan", root)
        assertEquals("A Channel", c.title)
        assertEquals("@achannel", c.handle)
        assertEquals("1.2M subscribers", c.subscribers)
        assertEquals("https://a/176", c.avatarUrl)
        assertEquals("https://b/1920", c.bannerUrl)
        assertEquals(false, c.subscribed)
        assertEquals("About us.", c.description)
        assertEquals(listOf("A playlist", "Videos"), c.shelves.map { it.title }) // Shorts shelf is empty after filtering
        assertEquals(listOf("u1", "u2"), c.uploads!!.items.map { it.id })
        assertEquals("UPLOADS_2", c.uploads!!.continuation)
    }

    @Test
    fun suggestionsParseTheJsonpAnswer() {
        val text = """window.google.ac.h(["rick ast",[["rick astley",0,[512]],["rick astley songs",0,[512,433]]],{"k":1,"q":"x"}])"""
        assertEquals(listOf("rick astley", "rick astley songs"), SuggestionsParser.parse(text))
        assertEquals(emptyList<String>(), SuggestionsParser.parse("not jsonp"))
    }
}
