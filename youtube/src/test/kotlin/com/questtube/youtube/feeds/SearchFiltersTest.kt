package com.questtube.youtube.feeds

import com.questtube.youtube.innertube.InMemoryVisitorStore
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.streams.ProjectionShape
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue #36: search filters. The expected params are YouTube's own `sp` values for the same filters, each
 * also sent to the TV `search` on 21 Dec 2026 and honoured (VR180, 360°, Live, Popularity, Today, and
 * Popularity with VR180). IDs and titles are invented.
 */
class SearchFiltersTest {
    @Test
    fun aPlainSearchSendsNoParams() {
        assertNull(SearchFilters.NONE.params)
        assertTrue(SearchFilters().isDefault)
        // 2D is ours, not YouTube's: nothing is asked of YouTube for it.
        assertNull(SearchFilters(format = SearchFormat.FLAT).params)
        assertFalse(SearchFilters(format = SearchFormat.FLAT).isDefault)
    }

    @Test
    fun eachFormatIsYouTubesOwnFilter() {
        val expected = mapOf(
            SearchFormat.VR180 to "EgPQAQE%3D",
            SearchFormat.SPHERE_360 to "EgJ4AQ%3D%3D",
            SearchFormat.THREE_D to "EgI4AQ%3D%3D",
            SearchFormat.LIVE to "EgJAAQ%3D%3D",
            SearchFormat.UHD_4K to "EgJwAQ%3D%3D",
            SearchFormat.HDR to "EgPIAQE%3D",
        )
        for ((format, params) in expected) assertEquals("$format", params, SearchFilters(format = format).params)
        assertEquals("every format but All and 2D is checked here", SearchFormat.entries.size - 2, expected.size)
    }

    @Test
    fun sortAndUploadDate() {
        assertEquals("CAM%3D", SearchFilters(sort = SearchSort.POPULARITY).params)
        assertEquals("EgIIAg%3D%3D", SearchFilters(uploaded = SearchUploaded.TODAY).params)
        assertEquals("EgIIAw%3D%3D", SearchFilters(uploaded = SearchUploaded.WEEK).params)
        assertEquals("EgIIBA%3D%3D", SearchFilters(uploaded = SearchUploaded.MONTH).params)
        assertEquals("EgIIBQ%3D%3D", SearchFilters(uploaded = SearchUploaded.YEAR).params)
    }

    @Test
    fun filtersCombineInOneMessage() {
        assertEquals("CAMSA9ABAQ%3D%3D", SearchFilters(SearchSort.POPULARITY, SearchFormat.VR180).params)
        // Upload date (field 1) before the format (field 26), inside the filters message (field 2).
        assertEquals("EgUIA9ABAQ%3D%3D", SearchFilters(format = SearchFormat.VR180, uploaded = SearchUploaded.WEEK).params)
        assertEquals("CAMSBAgFQAE%3D", SearchFilters(SearchSort.POPULARITY, SearchFormat.LIVE, SearchUploaded.YEAR).params)
    }

    @Test
    fun onlyTwoDTakesResultsOutHere() {
        val flat = VideoItem("v1", "T", null, null, null, null, null)
        val vr180 = flat.copy(id = "v2", immersive = ProjectionShape.VR180)
        val sphere = flat.copy(id = "v3", immersive = ProjectionShape.SPHERE_360)
        val channel = ChannelItem("UC1", "C", null, null)
        val twoD = SearchFilters(format = SearchFormat.FLAT)
        assertEquals(listOf(flat), listOf(flat, vr180, sphere, channel).filter(twoD::keeps))
        for (format in SearchFormat.entries - SearchFormat.FLAT) {
            assertEquals("$format", 4, listOf(flat, vr180, sphere, channel).count(SearchFilters(format = format)::keeps))
        }
    }

    @Test
    fun keysTellFilterCombinationsApart() {
        val all = SearchSort.entries.flatMap { s -> SearchFormat.entries.flatMap { f -> SearchUploaded.entries.map { u -> SearchFilters(s, f, u) } } }
        assertEquals(all.size, all.map { it.key }.toSet().size)
        assertEquals("relevance/any/any", SearchFilters.NONE.key)
    }

    // ---- What goes to YouTube ----

    private fun lockup(id: String, badge: String? = null) =
        """{"lockupViewModel":{"contentType":"LOCKUP_CONTENT_TYPE_VIDEO","contentId":"$id",
            "contentImage":{"thumbnailViewModel":{"image":{"sources":[{"url":"https://img/$id","width":640}]}}},
            "metadata":{"lockupMetadataViewModel":{"title":{"content":"T $id"},"metadata":{"contentMetadataViewModel":{"metadataRows":[
              {"metadataParts":[{"text":{"content":"Ch"}}]}
              ${if (badge != null) """,{"badges":[{"badgeViewModel":{"badgeText":"$badge"}}]}""" else ""}]}}}}}}"""

    private val firstPage = """{"contents":{"sectionListRenderer":{"contents":[{"shelfRenderer":{"content":{"horizontalListRenderer":{
        "items":[${lockup("flat0000001")},${lockup("vr180000001", "VR180")},${lockup("sphere00001", "360°")}],
        "continuations":[{"nextContinuationData":{"continuation":"PAGE_2"}}]}}}}]}}}"""

    private val nextPage = """{"continuationContents":{"horizontalListContinuation":{
        "items":[${lockup("vr180000002", "VR180")},${lockup("flat0000002")}]}}}"""

    /** A [TvYouTubeFeeds] whose requests are recorded and answered from here. */
    private fun feeds(bodies: MutableList<JsonObject>): TvYouTubeFeeds {
        val fake = Interceptor { chain ->
            val sent = Buffer().also { chain.request().body!!.writeTo(it) }.readUtf8()
            val body = Json.parseToJsonElement(sent).jsonObject
            bodies += body
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("ok")
                .body((if (body["continuation"] != null) nextPage else firstPage).toResponseBody("application/json".toMediaType())).build()
        }
        return TvYouTubeFeeds(InnerTube(OkHttpClient.Builder().addInterceptor(fake).build(), { "t" }, InMemoryVisitorStore()))
    }

    @Test
    fun aPlainSearchIsTheRequestItAlwaysWas() = runBlocking {
        val bodies = mutableListOf<JsonObject>()
        val page = feeds(bodies).search("waterfall")
        assertEquals("waterfall", bodies.single()["query"]!!.jsonPrimitive.content)
        assertNull(bodies.single()["params"])
        assertEquals(listOf("flat0000001", "vr180000001", "sphere00001"), page.items.map { it.id })
    }

    @Test
    fun aFilteredSearchCarriesItsParamsAndItsNextPageOnlyTheToken() = runBlocking {
        val bodies = mutableListOf<JsonObject>()
        val feeds = feeds(bodies)
        val filters = SearchFilters(SearchSort.POPULARITY, SearchFormat.VR180)
        val first = feeds.search("waterfall", filters = filters)
        assertEquals("CAMSA9ABAQ%3D%3D", bodies[0]["params"]!!.jsonPrimitive.content)
        assertEquals("waterfall", bodies[0]["query"]!!.jsonPrimitive.content)
        feeds.search("waterfall", first.continuation, filters)
        assertEquals("PAGE_2", bodies[1]["continuation"]!!.jsonPrimitive.content)
        assertNull("the token already holds the filter", bodies[1]["params"])
        assertNull(bodies[1]["query"])
        assertEquals(2, bodies.size)
    }

    @Test
    fun twoDAsksForEverythingAndLeavesTheImmersiveOnesOutOfEveryPage() = runBlocking {
        val bodies = mutableListOf<JsonObject>()
        val feeds = feeds(bodies)
        val twoD = SearchFilters(format = SearchFormat.FLAT)
        val first = feeds.search("waterfall", filters = twoD)
        assertNull(bodies[0]["params"])
        assertEquals(listOf("flat0000001"), first.items.map { it.id })
        assertEquals("the next page is still offered", "PAGE_2", first.continuation)
        assertEquals(listOf("flat0000002"), feeds.search("waterfall", first.continuation, twoD).items.map { it.id })
        assertEquals("one request a page, none to make up for what was left out", 2, bodies.size)
    }
}
