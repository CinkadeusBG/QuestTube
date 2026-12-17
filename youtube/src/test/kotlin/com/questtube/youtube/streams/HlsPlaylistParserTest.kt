package com.questtube.youtube.streams

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class HlsPlaylistParserTest {
    private val master = """
        #EXTM3U
        #EXT-X-INDEPENDENT-SEGMENTS
        #EXT-X-STREAM-INF:BANDWIDTH=1500000,CODECS="avc1.4d401f,mp4a.40.2",RESOLUTION=854x480,FRAME-RATE=30
        https://example.test/hls/480/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=4500000,CODECS="avc1.640028,mp4a.40.2",RESOLUTION=1920x1080,FRAME-RATE=30
        1080/index.m3u8
    """.trimIndent()

    @Test fun readsVariants() {
        assertTrue(HlsPlaylistParser.isMaster(master))
        val v = HlsPlaylistParser.master(master, "https://example.test/hls/master.m3u8")
        assertEquals(2, v.size)
        assertEquals(1080, v[1].height)
        assertEquals(1920, v[1].width)
        assertEquals(4_500_000L, v[1].bandwidth)
        assertEquals(30.0, v[1].fps!!, 0.0)
        assertEquals("avc1.640028,mp4a.40.2", v[1].codecs)
        assertEquals("https://example.test/hls/1080/index.m3u8", v[1].uri)
        assertEquals("https://example.test/hls/480/index.m3u8", v[0].uri)
    }

    @Test fun liveMediaPlaylistHasNoEnd() {
        val text = """
            #EXTM3U
            #EXT-X-TARGETDURATION:5
            #EXT-X-MEDIA-SEQUENCE:1200
            #EXTINF:5.0,
            seg/1200.ts
            #EXTINF:5.0,
            seg/1201.ts
        """.trimIndent()
        assertFalse(HlsPlaylistParser.isMaster(text))
        val m = HlsPlaylistParser.media(text, "https://example.test/hls/1080/index.m3u8")
        assertEquals(5, m.targetDurationSeconds)
        assertEquals(1200L, m.mediaSequence)
        assertEquals(listOf("https://example.test/hls/1080/seg/1200.ts", "https://example.test/hls/1080/seg/1201.ts"), m.segmentUris)
        assertFalse(m.ended)
    }

    @Test fun vodPlaylistEnds() {
        val m = HlsPlaylistParser.media("#EXTM3U\n#EXTINF:4,\na.ts\n#EXT-X-ENDLIST\n", "https://example.test/x.m3u8")
        assertTrue(m.ended)
    }
}
