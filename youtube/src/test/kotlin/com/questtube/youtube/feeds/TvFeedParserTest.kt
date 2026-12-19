package com.questtube.youtube.feeds

import com.questtube.youtube.innertube.InMemoryVisitorStore
import com.questtube.youtube.innertube.InnerTube
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvFeedParserTest {
    private fun fixture(name: String): JsonObject =
        Json.parseToJsonElement(javaClass.getResource("/fixtures/$name")!!.readText()).jsonObject

    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    @Test
    fun homeFlattensShelvesAndDropsAdsShortsAndRepeats() {
        val page = TvFeedParser.parse(fixture("tv-home.json"))
        assertEquals(listOf("vidvidvid01", "livelive001", "PLpodcastshow"), page.items.map { it.id })
        assertEquals("SECTION_TOKEN", page.continuation)
    }

    @Test
    fun videoTileFields() {
        val v = TvFeedParser.parse(fixture("tv-home.json")).items[0] as VideoItem
        assertEquals("First video", v.title)
        assertEquals("Channel One", v.channel)
        assertEquals("8:29", v.duration)
        assertEquals("16K views", v.views)
        assertEquals("1 day ago", v.published)
        assertEquals("https://i.ytimg.com/vi/vidvidvid01/hq720.jpg", v.thumbnailUrl)
        assertFalse(v.isLive)
    }

    @Test
    fun liveTileHasNoDurationAndIsMarkedLive() {
        val v = TvFeedParser.parse(fixture("tv-home.json")).items[1] as VideoItem
        assertTrue(v.isLive)
        assertNull(v.duration)
        assertEquals("1.2K watching", v.views)
    }

    @Test
    fun podcastTileThatOpensAPlaylistIsAPlaylist() {
        val p = TvFeedParser.parse(fixture("tv-home.json")).items[2] as PlaylistItem
        assertEquals("A podcast", p.title)
        assertEquals("629 episodes", p.videoCount)
    }

    private fun tile(id: String, type: String = "TILE_CONTENT_TYPE_VIDEO", select: String = """{"watchEndpoint":{"videoId":"$id"}}""") =
        """{"tileRenderer":{"contentType":"$type","contentId":"$id","metadata":{"tileMetadataRenderer":{"title":{"simpleText":"T $id"}}},"onSelectCommand":$select}}"""

    /** `FEchannels` (TV): one selected tab holding a shelf of round channel tiles, with the handle and subscriber lines. */
    @Test
    fun channelsListReadsEachSubscribedChannel() {
        fun channel(id: String, name: String, handle: String, subs: String) =
            """{"tileRenderer":{"style":"TILE_STYLE_YTLR_ROUND","contentType":"TILE_CONTENT_TYPE_CHANNEL","contentId":"$id",
              "header":{"tileHeaderRenderer":{"thumbnail":{"thumbnails":[{"url":"//yt3.example/$id=s88","width":88,"height":88},{"url":"//yt3.example/$id=s176","width":176,"height":176}]}}},
              "metadata":{"tileMetadataRenderer":{"title":{"simpleText":"$name"},"lines":[
                {"lineRenderer":{"items":[{"lineItemRenderer":{"text":{"simpleText":"$handle"}}}]}},
                {"lineRenderer":{"items":[{"lineItemRenderer":{"text":{"simpleText":"$subs"}}}]}}]}},
              "onSelectCommand":{"browseEndpoint":{"browseId":"$id"}}}}"""
        val root = json(
            """{"contents":{"tvBrowseRenderer":{"content":{"tvSecondaryNavRenderer":{"sections":[{"tvSecondaryNavSectionRenderer":{"tabs":[
              {"tabRenderer":{"selected":true,"content":{"tvSurfaceContentRenderer":{"content":{"sectionListRenderer":{"contents":[
                {"shelfRenderer":{"content":{"horizontalListRenderer":{"items":[
                  ${channel("UCaaaaaaaaaaaaaaaaaaaaaa", "Channel A", "@channelA", "567 subscribers")},
                  ${channel("UCbbbbbbbbbbbbbbbbbbbbbb", "Channel B", "@channelB", "12.6K subscribers")}
                ]}}}}]}}}}}}]}}]}}}}}"""
        )
        val page = TvFeedParser.parse(root)
        assertEquals(listOf("UCaaaaaaaaaaaaaaaaaaaaaa", "UCbbbbbbbbbbbbbbbbbbbbbb"), page.items.map { it.id })
        val a = page.items[0] as ChannelItem
        assertEquals("Channel A", a.title)
        assertEquals("@channelA", a.subtitle)
        assertEquals("https://yt3.example/UCaaaaaaaaaaaaaaaaaaaaaa=s176", a.thumbnailUrl)
        assertNull(page.continuation)
    }

    @Test
    fun subscriptionsReadsOnlyTheSelectedTab() {
        val root = json(
            """{"contents":{"tvBrowseRenderer":{"content":{"tvSecondaryNavRenderer":{"title":{"simpleText":"Subscriptions"},"sections":[{"tvSecondaryNavSectionRenderer":{"tabs":[
              {"tabRenderer":{"title":"All","selected":true,"content":{"tvSurfaceContentRenderer":{"content":{"sectionListRenderer":{
                 "contents":[{"shelfRenderer":{"content":{"horizontalListRenderer":{"items":[${tile("aaaaaaaaaa1")},${tile("aaaaaaaaaa2")}]}}}}],
                 "continuations":[{"nextContinuationData":{"continuation":"ALL_TOKEN"}}]}}}}}},
              {"tabRenderer":{"title":"A channel","content":{"tvSurfaceContentRenderer":{"content":{"gridRenderer":{"items":[${tile("bbbbbbbbbb1")}]}}}}}}
            ]}}]}}}}}"""
        )
        val page = TvFeedParser.parse(root)
        assertEquals(listOf("aaaaaaaaaa1", "aaaaaaaaaa2"), page.items.map { it.id })
        assertEquals("ALL_TOKEN", page.continuation)
        assertEquals("Subscriptions", page.title)
    }

    @Test
    fun continuationResponseIsRead() {
        val root = json(
            """{"continuationContents":{"sectionListContinuation":{
                 "contents":[{"shelfRenderer":{"content":{"horizontalListRenderer":{"items":[${tile("ccccccccccc")}],"continuations":[{"nextContinuationData":{"continuation":"SHELF"}}]}}}}],
                 "continuations":[{"nextContinuationData":{"continuation":"PAGE3"}}]}}}"""
        )
        val page = TvFeedParser.parse(root)
        assertEquals(listOf("ccccccccccc"), page.items.map { it.id })
        assertEquals("PAGE3", page.continuation)
    }

    @Test
    fun playlistPageReadsTheVideoListInOrderAndTakesTheTitleFromTheHeader() {
        val root = json(
            """{"contents":{"tvBrowseRenderer":{"content":{"tvSurfaceContentRenderer":{"content":{"twoColumnRenderer":{
                 "leftColumn":{"entityMetadataRenderer":{"title":{"simpleText":"My list"}}},
                 "rightColumn":{"playlistVideoListRenderer":{"contents":[${tile("v3333333333")},${tile("v1111111111")},${tile("v2222222222")}]}}}}}}}}}"""
        )
        val page = TvFeedParser.parse(root)
        assertEquals(listOf("v3333333333", "v1111111111", "v2222222222"), page.items.map { it.id })
        assertEquals("My list", page.title)
        assertNull(page.continuation)
    }

    @Test
    fun aTileBadged360IsImmersive() {
        val t = json("""{"contentType":"TILE_CONTENT_TYPE_VIDEO","contentId":"vvvvvvvvvv1","metadata":{"tileMetadataRenderer":{"title":{"simpleText":"T"},
            "lines":[{"lineRenderer":{"items":[{"lineItemRenderer":{"badge":{"metadataBadgeRenderer":{"style":"BADGE_STYLE_TYPE_SIMPLE","label":"360°"}}}}]}}]}},
            "onSelectCommand":{"watchEndpoint":{"videoId":"vvvvvvvvvv1"}}}""")
        assertEquals(com.questtube.youtube.streams.ProjectionShape.SPHERE_360, (TvFeedParser.tile(t) as VideoItem).immersive)
    }

    @Test
    fun playlistTileDropsTheVlPrefix() {
        val item = TvFeedParser.tile(json(tile("x", "TILE_CONTENT_TYPE_PLAYLIST", """{"browseEndpoint":{"browseId":"VLWL"}}"""))["tileRenderer"]!!.jsonObject)
        assertEquals("WL", (item as PlaylistItem).id)
    }

    @Test
    fun firstPagesAreCachedAndContinuationsAreNot() = runBlocking {
        var requests = 0
        val fake = Interceptor { chain ->
            requests++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("ok")
                .body("""{"contents":{"gridRenderer":{"items":[${tile("ddddddddddd")}],"continuations":[{"nextContinuationData":{"continuation":"N"}}]}}}"""
                    .toResponseBody("application/json".toMediaType())).build()
        }
        var now = 0L
        val feeds = TvYouTubeFeeds(InnerTube(OkHttpClient.Builder().addInterceptor(fake).build(), { "t" }, InMemoryVisitorStore()), cacheMs = 1000, clock = { now })
        feeds.feed(Feed.HISTORY)
        feeds.feed(Feed.HISTORY)
        assertEquals(1, requests)
        feeds.feed(Feed.HISTORY, "N")
        feeds.feed(Feed.HISTORY, "N")
        assertEquals(3, requests)
        now = 2000
        feeds.feed(Feed.HISTORY)
        assertEquals(4, requests)
    }
}
