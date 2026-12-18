package com.questtube.youtube.streams

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PlaybackPrepTest {
    private fun v(itag: Int, codec: String, h: Int, fps: Int = 30, hdr: Boolean = false, ranges: Boolean = true) = StreamFormat(
        itag = itag, mimeType = if (codec == "avc1") "video/mp4; codecs=\"avc1.640028\"" else if (codec == "av01") "video/mp4; codecs=\"av01.0.08M.08\"" else "video/webm; codecs=\"vp9\"",
        width = h * 16 / 9, height = h, fps = fps, bitrate = h * 1000L, contentLength = 1, url = "https://v.example/$itag?a=1&b=2",
        needsSignatureSolving = false, hasNParameter = false, isHdr = hdr,
        initRange = if (ranges) 0L..700L else null, indexRange = if (ranges) 701L..1900L else null,
    )
    private fun a(itag: Int, codec: String, bitrate: Long, track: String? = null) = StreamFormat(
        itag = itag, mimeType = if (codec == "opus") "audio/webm; codecs=\"opus\"" else "audio/mp4; codecs=\"mp4a.40.2\"",
        width = null, height = null, fps = null, bitrate = bitrate, contentLength = 1, url = "https://a.example/$itag",
        needsSignatureSolving = false, hasNParameter = false, audioTrack = track, initRange = 0L..10L, indexRange = 11L..20L,
    )
    private fun streams(vararg f: StreamFormat) = ResolvedStreams("x", "test", 100, false, f.toList())
    private val any: (String, Int, Int, Double) -> Boolean = { _, _, _, _ -> true }

    @Test fun highestThenFpsThenAv1AndNoHdr() {
        val s = streams(v(1, "vp9", 2160, 60), v(2, "av01", 2160, 60), v(3, "av01", 4320, 60, hdr = true), v(4, "av01", 2160, 30), a(5, "mp4a", 128), a(6, "opus", 120))
        val sel = FormatSelector.select(s, decodable = any)!!
        assertEquals(2, sel.video.itag)
        assertEquals(6, sel.audio.itag)
    }

    @Test fun respectsDecoderAndMaxHeightAndNeedsRanges() {
        val s = streams(v(1, "av01", 4320, 60), v(2, "vp9", 2160, 60), v(3, "av01", 1440, 60, ranges = false), v(4, "avc1", 1080, 30), a(5, "opus", 120))
        assertEquals(2, FormatSelector.select(s, decodable = { _, _, h, _ -> h < 4320 })!!.video.itag)
        assertEquals(4, FormatSelector.select(s, maxHeight = 1440, decodable = any)!!.video.itag)
        assertNull(FormatSelector.select(streams(v(1, "av01", 1080)), decodable = any))
    }

    @Test fun qualitiesAreThePlayableHeightsHighestFirst() {
        val s = streams(v(1, "av01", 4320, 60), v(2, "vp9", 2160, 60), v(3, "av01", 2160, 30), v(4, "av01", 1440, 60, ranges = false),
            v(5, "avc1", 1080, 30), v(6, "vp9", 720, 30, hdr = true), a(7, "opus", 120))
        val decodable: (String, Int, Int, Double) -> Boolean = { _, _, h, _ -> h < 4320 }
        val q = FormatSelector.qualities(s, decodable)
        assertEquals(listOf(2160, 1080), q)
        // Each one selects a format of exactly that height.
        for (h in q) assertEquals(h, FormatSelector.select(s, h, decodable)!!.video.height)
    }

    @Test fun prefersTheOriginalAudioTrack() {
        val s = streams(v(1, "avc1", 1080), a(2, "opus", 160, "French"), a(3, "opus", 120, "English (original)"))
        assertEquals(3, FormatSelector.select(s, decodable = any)!!.audio.itag)
    }

    @Test fun manifestHasBothStreamsWithRanges() {
        val sel = Selection(v(1, "av01", 2160, 60), a(2, "opus", 120))
        val mpd = DashManifest.build(sel, 213)
        assertTrue(mpd.contains("""mediaPresentationDuration="PT213S""""))
        assertTrue(mpd.contains("""codecs="av01.0.08M.08" bandwidth="2160000" width="3840" height="2160" frameRate="60""""))
        assertTrue(mpd.contains("<BaseURL>https://v.example/1?a=1&amp;b=2</BaseURL>"))
        assertTrue(mpd.contains("""<SegmentBase indexRange="701-1900"><Initialization range="0-700"/></SegmentBase>"""))
        assertTrue(mpd.contains("""mimeType="audio/webm""""))
    }

    private class Fake(override val name: String, val answer: () -> ResolvedStreams) : StreamResolver {
        var calls = 0
        override suspend fun resolve(videoId: String): ResolvedStreams { calls++; return answer() }
    }

    @Test fun botCheckPausesAResolverButNotTheFreshInstallOne() = runBlocking {
        var fresh = true
        val vr = Fake("vr") { throw StreamException(StreamFailure.BOT_CHECK, "not a bot", withoutVisitorId = fresh) }
        val np = Fake("np") { streams(v(1, "vp9", 2160)) }
        val chain = ResolverChain(listOf(vr, np))
        assertEquals("test", chain.resolve("a").resolver)
        assertEquals(1, vr.calls)
        chain.resolve("b")
        assertEquals(2, vr.calls) // the fresh-install refusal did not pause it
        fresh = false
        chain.resolve("c")
        chain.resolve("d")
        assertEquals(3, vr.calls) // a real bot check did
        assertEquals(4, np.calls)
    }

    @Test fun unplayableEverywhereReportsUnplayable() = runBlocking {
        val vr = Fake("vr") { throw StreamException(StreamFailure.UNPLAYABLE, "age") }
        val np = Fake("np") { throw StreamException(StreamFailure.ERROR, "x") }
        try { ResolverChain(listOf(vr, np)).resolve("a"); fail() } catch (e: StreamException) { assertEquals(StreamFailure.UNPLAYABLE, e.failure) }
    }
}
