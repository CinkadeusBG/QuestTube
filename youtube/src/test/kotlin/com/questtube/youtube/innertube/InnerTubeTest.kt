package com.questtube.youtube.innertube

import com.questtube.youtube.ClientProfiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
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

class InnerTubeTest {
    /** Answers every request with the next canned (code, body) and records what was sent. No network. */
    private class Fake(vararg replies: Pair<Int, String>) : Interceptor {
        val queue = ArrayDeque(replies.toList())
        val sent = mutableListOf<Request>()
        val bodies = mutableListOf<JsonObject>()
        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            sent += req
            bodies += Json.parseToJsonElement(Buffer().also { req.body!!.writeTo(it) }.readUtf8()).jsonObject
            val (code, body) = queue.removeFirst()
            return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("x")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }
    }

    private fun client(fake: Fake, token: (() -> String)? = null, visitor: VisitorStore = InMemoryVisitorStore()) =
        InnerTube(OkHttpClient.Builder().addInterceptor(fake).build(), token, visitor)

    private val browse = buildJsonObject { put("browseId", "X") }

    @Test
    fun everyProfileAsksForEnglish() {
        for (p in ClientProfiles.all) {
            val c = InnerTube.context(p)["client"]!!.jsonObject
            assertEquals("en", c["hl"]!!.jsonPrimitive.content)
            assertEquals("US", c["gl"]!!.jsonPrimitive.content)
            assertEquals(p.name, c["clientName"]!!.jsonPrimitive.content)
        }
    }

    @Test
    fun androidVrSendsItsDeviceFields() {
        val c = InnerTube.context(ClientProfiles.ANDROID_VR)["client"]!!.jsonObject
        assertEquals("Oculus", c["deviceMake"]!!.jsonPrimitive.content)
        assertEquals(32, c["androidSdkVersion"]!!.jsonPrimitive.int)
    }

    @Test
    fun signedOutLearnsVisitorIdThenReusesIt() {
        val fake = Fake(200 to """{"responseContext":{"visitorData":"VIS1"}}""", 200 to "{}")
        val it = client(fake, token = { "tok" })
        it.call(ClientProfiles.WEB, "browse", browse)
        it.call(ClientProfiles.WEB, "browse", browse)
        assertNull(fake.sent[0].header("Authorization"))
        assertNull(fake.sent[0].header("X-Goog-Visitor-Id"))
        assertEquals("VIS1", fake.sent[1].header("X-Goog-Visitor-Id"))
        assertEquals("VIS1", fake.bodies[1]["context"]!!.jsonObject["client"]!!.jsonObject["visitorData"]!!.jsonPrimitive.content)
        assertEquals("X", fake.bodies[1]["browseId"]!!.jsonPrimitive.content)
        assertEquals("1", fake.sent[1].header("X-YouTube-Client-Name"))
    }

    @Test
    fun signedInSendsTokenAndNoVisitorId() {
        val visitor = InMemoryVisitorStore().apply { save("VIS1") }
        val fake = Fake(200 to """{"responseContext":{"visitorData":"VIS2"}}""")
        client(fake, token = { "tok" }, visitor = visitor).call(ClientProfiles.TV, "browse", browse)
        assertEquals("Bearer tok", fake.sent[0].header("Authorization"))
        assertNull(fake.sent[0].header("X-Goog-Visitor-Id"))
        assertEquals("VIS1", visitor.load())
    }

    @Test
    fun aRefusalIsThrownOnceAndNeverRetried() {
        val fake = Fake(403 to """{"error":{"status":"PERMISSION_DENIED","message":"nope"}}""", 200 to "{}")
        try {
            client(fake, token = { "secret-token" }).call(ClientProfiles.TV, "browse", browse)
            fail("expected a throw")
        } catch (e: InnerTubeException) {
            assertEquals(403, e.httpCode)
            assertTrue(e.message!!.contains("PERMISSION_DENIED"))
            assertFalse(e.message!!.contains("secret-token"))
        }
        assertEquals(1, fake.sent.size)
    }

    @Test
    fun signedInProfileWithNoAccountSendsNothing() {
        val fake = Fake(200 to "{}")
        try {
            client(fake, token = null).call(ClientProfiles.TV, "browse", browse)
            fail("expected a throw")
        } catch (e: InnerTubeException) {
            assertNull(e.httpCode)
        }
        assertEquals(0, fake.sent.size)
    }

    @Test
    fun textReadsSimpleTextAndRuns() {
        val o = Json.parseToJsonElement("""{"a":{"simpleText":"Home"},"b":{"runs":[{"text":"1.2K "},{"text":"views"}]}}""").jsonObject
        assertEquals("Home", JsonTree.text(o["a"]))
        assertEquals("1.2K views", JsonTree.text(o["b"]))
        assertEquals(4, JsonTree.objects(o).count { it.containsKey("simpleText") || it.containsKey("runs") || it.containsKey("text") })
    }
}
