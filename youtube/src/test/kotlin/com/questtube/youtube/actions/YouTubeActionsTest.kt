package com.questtube.youtube.actions

import com.questtube.youtube.auth.AccountInfo
import com.questtube.youtube.innertube.InMemoryVisitorStore
import com.questtube.youtube.innertube.InnerTube
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class YouTubeActionsTest {
    private class Fake(vararg replies: String) : Interceptor {
        val queue = ArrayDeque(replies.toList())
        val sent = mutableListOf<Pair<Request, JsonObject>>()
        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            sent += req to Json.parseToJsonElement(Buffer().also { req.body!!.writeTo(it) }.readUtf8()).jsonObject
            return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(queue.removeFirst().toResponseBody("application/json".toMediaType())).build()
        }
    }

    private fun innerTube(fake: Fake) =
        InnerTube(OkHttpClient.Builder().addInterceptor(fake).build(), { "token" }, InMemoryVisitorStore())

    private fun guard(named: String?, signedIn: Boolean, handle: String?, calls: IntArray = IntArray(1)) =
        TestAccountWriteGuard(named, { signedIn }) { calls[0]++; AccountInfo("Test", handle) }

    private fun refused(block: suspend () -> Unit) {
        try { runBlocking { block() }; fail("expected a refusal") } catch (_: WriteRefusedException) {}
    }

    @Test
    fun refusesWithoutSendingWhenNoAccountIsNamed() {
        val fake = Fake()
        val calls = IntArray(1)
        val actions = TvYouTubeActions(innerTube(fake), guard(null, true, "@test", calls))
        refused { actions.like("abcdefghijk") }
        assertTrue(fake.sent.isEmpty())
        assertEquals(0, calls[0])
    }

    @Test
    fun refusesWithoutSendingWhenSignedOut() {
        val fake = Fake()
        val calls = IntArray(1)
        val actions = TvYouTubeActions(innerTube(fake), guard("@test", false, "@test", calls))
        refused { actions.subscribe("UCxxxxxxxxxxxxxxxxxxxxxx") }
        refused { actions.removeFromWatchLater("abcdefghijk") }
        assertTrue(fake.sent.isEmpty())
        assertEquals(0, calls[0])
    }

    @Test
    fun refusesAnotherAccount() {
        val fake = Fake()
        val actions = TvYouTubeActions(innerTube(fake), guard("@test", true, "@owner"))
        refused { actions.saveToWatchLater("abcdefghijk") }
        assertTrue(fake.sent.isEmpty())
    }

    @Test
    fun testAccountWritesWithYouTubeJsBodies() = runBlocking {
        val fake = Fake("{}", "{}", "{}")
        val calls = IntArray(1)
        val actions = TvYouTubeActions(innerTube(fake), guard("@Test", true, "@test", calls))
        actions.like("abcdefghijk")
        actions.subscribe("UCxxxxxxxxxxxxxxxxxxxxxx")
        actions.saveToWatchLater("abcdefghijk")
        assertEquals(1, calls[0]) // the account is read once per run
        val (likeReq, likeBody) = fake.sent[0]
        assertTrue(likeReq.url.encodedPath.endsWith("/like/like"))
        assertEquals("abcdefghijk", likeBody["target"]!!.jsonObject["videoId"]!!.jsonPrimitive.content)
        assertEquals("TVHTML5", likeBody["context"]!!.jsonObject["client"]!!.jsonObject["clientName"]!!.jsonPrimitive.content)
        val (subReq, subBody) = fake.sent[1]
        assertTrue(subReq.url.encodedPath.endsWith("/subscription/subscribe"))
        assertEquals("EgIIAhgA", subBody["params"]!!.jsonPrimitive.content)
        val save = fake.sent[2].second["actions"]!!.jsonArray[0].jsonObject
        assertEquals("ACTION_ADD_VIDEO", save["action"]!!.jsonPrimitive.content)
    }

    private val watchLater = """
        {"contents":{"tvBrowseRenderer":{"content":{"tvSurfaceContentRenderer":{"content":{"twoColumnRenderer":{"rightColumn":{"playlistVideoListRenderer":{"contents":[
          {"tileRenderer":{"contentId":"aaaaaaaaaaa","menu":{"menuRenderer":{"items":[{"menuServiceItemRenderer":{"serviceEndpoint":{"playlistEditEndpoint":{"playlistId":"WL","actions":[{"setVideoId":"SET_A","action":"ACTION_REMOVE_VIDEO"}],"params":"CAFAAQ%3D%3D"}}}}]}}}},
          {"tileRenderer":{"contentId":"bbbbbbbbbbb","menu":{"menuRenderer":{"items":[{"menuServiceItemRenderer":{"serviceEndpoint":{"playlistEditEndpoint":{"playlistId":"WL","actions":[{"setVideoId":"SET_B","action":"ACTION_REMOVE_VIDEO"}],"params":"CAFAAQ%3D%3D"}}}}]}}}}
        ]}}}}}}}}}
    """.trimIndent()

    @Test
    fun removeFromWatchLaterUsesTheTilesEntryId() = runBlocking {
        val fake = Fake(watchLater, "{}")
        val actions = TvYouTubeActions(innerTube(fake), guard("@test", true, "@test"))
        assertTrue(actions.removeFromWatchLater("bbbbbbbbbbb"))
        val body = fake.sent[1].second
        assertTrue(fake.sent[1].first.url.encodedPath.endsWith("/browse/edit_playlist"))
        val action = body["actions"]!!.jsonArray[0].jsonObject
        assertEquals("ACTION_REMOVE_VIDEO", action["action"]!!.jsonPrimitive.content)
        assertEquals("SET_B", action["setVideoId"]!!.jsonPrimitive.content)
        assertEquals("CAFAAQ%3D%3D", body["params"]!!.jsonPrimitive.content)
    }

    @Test
    fun removeFromWatchLaterSendsNothingWhenAbsent() = runBlocking {
        val fake = Fake(watchLater)
        val actions = TvYouTubeActions(innerTube(fake), guard("@test", true, "@test"))
        assertFalse(actions.removeFromWatchLater("ccccccccccc"))
        assertEquals(1, fake.sent.size) // the read only
        assertNull(WatchLaterParser.removeEndpoint(Json.parseToJsonElement(watchLater), "ccccccccccc"))
    }
}
