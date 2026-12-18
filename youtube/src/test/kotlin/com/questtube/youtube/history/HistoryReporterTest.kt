package com.questtube.youtube.history

import com.questtube.youtube.actions.WriteGuard
import com.questtube.youtube.actions.WriteRefusedException
import com.questtube.youtube.innertube.InMemoryVisitorStore
import com.questtube.youtube.innertube.InnerTube
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

class HistoryReporterTest {
    private class Fake(vararg replies: String) : Interceptor {
        val queue = ArrayDeque(replies.toList())
        val sent = mutableListOf<Request>()
        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            sent += req
            return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(queue.removeFirst().toResponseBody("text/plain".toMediaType())).build()
        }
    }

    private fun innerTube(fake: Fake) =
        InnerTube(OkHttpClient.Builder().addInterceptor(fake).build(), { "token" }, InMemoryVisitorStore())

    // Shapes as seen 17 Dec 2026; IDs and hosts' query values invented.
    private val iframe = """var scriptUrl = 'https:\/\/www.youtube.com\/s\/player\/0123abcd\/www-widgetapi.vflset\/www-widgetapi.js';"""
    private val script = """var a={x:1,signatureTimestamp:20801001,y:2};"""
    private val player = """{"playabilityStatus":{"status":"OK"},"playbackTracking":{
        "videostatsPlaybackUrl":{"baseUrl":"https://s.youtube.com/api/stats/playback?cl=1&docid=abcdefghijk&ei=E&el=leanback&len=212&ns=yt"},
        "videostatsWatchtimeUrl":{"baseUrl":"https://s.youtube.com/api/stats/watchtime?cl=1&docid=abcdefghijk&ei=E&el=leanback&len=212&ns=yt"}}}"""

    @Test
    fun readsTheTimestampFromTheTvScript() {
        val fake = Fake(iframe, script)
        val info = TvPlayerScript(innerTube(fake)).info()
        assertEquals("0123abcd", info.playerId)
        assertEquals(20801001, info.signatureTimestamp)
        assertTrue(fake.sent[1].url.toString().endsWith("/s/player/0123abcd/tv-player-ias-tcl.vflset/tv-player-ias-tcl.js"))
    }

    @Test
    fun startThenWatchTimeShareOneCpn() = runBlocking {
        val fake = Fake(iframe, script, player, "", "")
        val report = TvHistoryReporter(innerTube(fake), TvPlayerScript(innerTube(fake)), WriteGuard.ALLOW_ALL, Random(1))
            .start("abcdefghijk")
        assertNotNull(report)
        report!!.watched(10.0, 20.0)
        val playerReq = fake.sent[2]
        assertTrue(playerReq.url.encodedPath.endsWith("/player"))
        val playback = fake.sent[3].url
        val watchtime = fake.sent[4].url
        assertEquals("/api/stats/playback", playback.encodedPath)
        assertEquals("2", playback.queryParameter("ver"))
        assertEquals(16, playback.queryParameter("cpn")!!.length)
        assertEquals(playback.queryParameter("cpn"), watchtime.queryParameter("cpn"))
        assertEquals("leanback", watchtime.queryParameter("el"))
        assertEquals("10.000", watchtime.queryParameter("st"))
        assertEquals("20.000", watchtime.queryParameter("et"))
        assertEquals("20.000", watchtime.queryParameter("cmt"))
        assertEquals("Bearer token", fake.sent[4].header("Authorization"))
    }

    @Test
    fun refusedGuardSendsNothing() {
        val fake = Fake()
        val reporter = TvHistoryReporter(innerTube(fake), TvPlayerScript(innerTube(fake)),
            WriteGuard { throw WriteRefusedException("no") })
        try { runBlocking { reporter.start("abcdefghijk") }; fail() } catch (_: WriteRefusedException) {}
        assertTrue(fake.sent.isEmpty())
    }

    @Test
    fun noTrackingUrlsMeansNoReport() {
        assertNull(TrackingUrls.from(Json.parseToJsonElement("""{"playabilityStatus":{"status":"OK"}}""")))
        val url = TrackingUrls.playback("https://s.youtube.com/api/stats/playback?len=10", "c", 0.0).toHttpUrl()
        assertEquals("0.000", url.queryParameter("cmt"))
    }
}
