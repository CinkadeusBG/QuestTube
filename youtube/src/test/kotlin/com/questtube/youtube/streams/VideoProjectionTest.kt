package com.questtube.youtube.streams

import com.questtube.youtube.feeds.LockupParser
import com.questtube.youtube.feeds.VideoItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shapes trimmed from signed-in TV `player` and `search` responses seen 18 Dec 2026. IDs are invented. */
class VideoProjectionTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private fun player(videoProjection: String, partialSpherical: Boolean? = null) = json("""{
        "streamingData":{
          "formats":[{"itag":18,"mimeType":"video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"","projectionType":"RECTANGULAR"}],
          "adaptiveFormats":[
            {"itag":251,"mimeType":"audio/webm; codecs=\"opus\"","projectionType":"RECTANGULAR"},
            {"itag":313,"mimeType":"video/webm; codecs=\"vp9\"","projectionType":"$videoProjection"},
            {"itag":137,"mimeType":"video/mp4; codecs=\"avc1.640028\"","projectionType":"$videoProjection"}]}
        ${partialSpherical?.let { ""","playerConfig":{"vrConfig":{"partialSpherical":$it}}""" } ?: ""}}""")

    @Test fun flatVideo() {
        val p = VideoProjection.fromPlayer(player("RECTANGULAR"))
        assertEquals(VideoProjection.FLAT, p)
        assertFalse(p.isImmersive)
    }

    @Test fun mono360() {
        assertEquals(VideoProjection(ProjectionShape.SPHERE_360, StereoLayout.MONO, "EQUIRECTANGULAR"),
            VideoProjection.fromPlayer(player("EQUIRECTANGULAR")))
    }

    @Test fun stereo360TopBottom() {
        assertEquals(VideoProjection(ProjectionShape.SPHERE_360, StereoLayout.TOP_BOTTOM, "EQUIRECTANGULAR_THREED_TOP_BOTTOM"),
            VideoProjection.fromPlayer(player("EQUIRECTANGULAR_THREED_TOP_BOTTOM")))
    }

    @Test fun vr180OnTvIsRectangularWithPartialSpherical() {
        val p = VideoProjection.fromPlayer(player("RECTANGULAR", partialSpherical = true))
        assertEquals(ProjectionShape.VR180, p.shape)
        assertTrue(p.isImmersive)
    }

    @Test fun vr180OnAndroidVrIsMesh() {
        val f = StreamFormat(399, "video/mp4; codecs=\"av01.0.08M.08\"", 1920, 1920, 30, null, null, "u", false, hasNParameter = false, projection = "MESH")
        assertEquals(ProjectionShape.VR180, VideoProjection.fromFormats(listOf(f)).shape)
    }

    @Test fun anUnknownLayoutShowsFlatAndKeepsItsName() {
        val p = VideoProjection.fromPlayer(player("SOMETHING_NEW"))
        assertEquals(ProjectionShape.FLAT, p.shape)
        assertEquals("SOMETHING_NEW", p.raw)
    }

    @Test fun searchTilesCarryTheImmersiveBadge() {
        fun lockup(id: String, badge: String) = json("""{"contentType":"LOCKUP_CONTENT_TYPE_VIDEO","contentId":"$id",
            "contentImage":{"thumbnailViewModel":{"image":{"sources":[{"url":"https://img/$id","width":640}]}}},
            "metadata":{"lockupMetadataViewModel":{"title":{"content":"T"},"metadata":{"contentMetadataViewModel":{"metadataRows":[
              {"metadataParts":[{"text":{"content":"Ch"}}]},
              {"metadataParts":[{"text":{"content":"1K views"}}],"badges":[{"badgeViewModel":{"badgeText":"8K"}},{"badgeViewModel":{"badgeText":"$badge"}}]}]}}}}}""")
        assertEquals(ProjectionShape.VR180, (LockupParser.lockup(lockup("vvvvvvvvvv1", "VR180")) as VideoItem).immersive)
        assertEquals(ProjectionShape.SPHERE_360, (LockupParser.lockup(lockup("vvvvvvvvvv2", "360°")) as VideoItem).immersive)
        assertEquals(ProjectionShape.FLAT, (LockupParser.lockup(lockup("vvvvvvvvvv3", "4K")) as VideoItem).immersive)
    }
}
