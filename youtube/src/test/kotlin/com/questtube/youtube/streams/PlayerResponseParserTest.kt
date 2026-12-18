package com.questtube.youtube.streams

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Shapes trimmed from Android VR `player` responses seen 17 Dec 2026. URLs are invented. */
class PlayerResponseParserTest {
    private fun parse(s: String) = PlayerResponseParser.parse("vvvvvvvvvv1", "android_vr", Json.parseToJsonElement(s).jsonObject)

    @Test
    fun readsFormatsProjectionAndSolvingNeeds() {
        val r = parse(
            """{"playabilityStatus":{"status":"OK"},
                "videoDetails":{"lengthSeconds":"249","isLive":false},
                "streamingData":{"adaptiveFormats":[
                  {"itag":571,"mimeType":"video/mp4; codecs=\"av01.0.17M.08\"","width":7680,"height":4096,"fps":60,"bitrate":"31000000",
                   "contentLength":"900","url":"https://rr.example/videoplayback?itag=571&c=ANDROID_VR","projectionType":"MESH",
                   "initRange":{"start":"0","end":"699"},"indexRange":{"start":"700","end":"1999"}},
                  {"itag":315,"mimeType":"video/webm; codecs=\"vp9\"","width":3840,"height":2160,"fps":60,
                   "signatureCipher":"s=abc&sp=sig&url=https%3A%2F%2Frr.example%2Fvideoplayback%3Fn%3Dxyz","colorInfo":{"transferCharacteristics":"COLOR_TRANSFER_CHARACTERISTICS_SMPTEST2084"}},
                  {"itag":251,"mimeType":"audio/webm; codecs=\"opus\"","bitrate":"160000","url":"https://rr.example/a?itag=251","audioTrack":{"displayName":"English original"}}
                ]}}"""
        )
        assertEquals(249L, r.durationSeconds)
        assertFalse(r.isLive)
        val top = r.highest!!
        assertEquals(571, top.itag)
        assertEquals("av01", top.codec)
        assertEquals("MESH", top.projection)
        assertFalse(top.needsSignatureSolving)
        assertFalse(top.hasNParameter)
        assertEquals(0L..699L, top.initRange)
        val ciphered = r.formats.first { it.itag == 315 }
        assertTrue(ciphered.needsSignatureSolving)
        assertTrue(ciphered.hasNParameter)
        assertTrue(ciphered.isHdr)
        assertEquals(listOf(251), r.audio.map { it.itag })
        assertEquals("English original", r.audio[0].audioTrack)
    }

    private fun failure(json: String): StreamException =
        try { parse(json); fail("expected a throw"); throw IllegalStateException() } catch (e: StreamException) { e }

    @Test
    fun ageGateIsUnplayable() {
        val e = failure("""{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in to confirm your age"}}""")
        assertEquals(StreamFailure.UNPLAYABLE, e.failure)
        assertTrue(e.message!!.contains("confirm your age"))
    }

    @Test
    fun botCheckIsItsOwnKind() {
        val e = failure("""{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in to confirm you’re not a bot"}}""")
        assertEquals(StreamFailure.BOT_CHECK, e.failure)
    }

    @Test
    fun okWithoutStreamingDataIsAnError() {
        assertEquals(StreamFailure.ERROR, failure("""{"playabilityStatus":{"status":"OK"}}""").failure)
    }

    @Test
    fun liveCarriesManifests() {
        val r = parse("""{"playabilityStatus":{"status":"OK"},"videoDetails":{"isLive":true},
            "streamingData":{"hlsManifestUrl":"https://m.example/hls","dashManifestUrl":"https://m.example/dash","adaptiveFormats":[]}}""")
        assertTrue(r.isLive)
        assertEquals("https://m.example/hls", r.hlsManifestUrl)
    }
}
