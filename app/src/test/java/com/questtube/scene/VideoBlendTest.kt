package com.questtube.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #56: Blend Mode's fade width and labels, without a headset. */
class VideoBlendTest {
    @Test fun offMeansNoFade() {
        assertEquals(0f, VideoBlend.fadeWidth(false, 1f), 0f)
        assertEquals(0f, VideoBlend.fadeWidth(false, 0f), 0f)
    }

    @Test fun theSliderMovesTheFadeFromAThinEdgeToAWideOne() {
        assertEquals(VideoBlend.MIN_FADE, VideoBlend.fadeWidth(true, 0f), 1e-6f)
        assertEquals(VideoBlend.MAX_FADE, VideoBlend.fadeWidth(true, 1f), 1e-6f)
        val mid = VideoBlend.fadeWidth(true, 0.5f)
        assertTrue(mid > VideoBlend.MIN_FADE && mid < VideoBlend.MAX_FADE)
        assertEquals(VideoBlend.DEFAULT_AMOUNT, VideoBlend.clampAmount(VideoBlend.DEFAULT_AMOUNT), 0f)
    }

    @Test fun amountsOutsideTheSliderAreClamped() {
        assertEquals(0f, VideoBlend.clampAmount(-1f), 0f)
        assertEquals(1f, VideoBlend.clampAmount(2f), 0f)
        assertEquals(VideoBlend.MAX_FADE, VideoBlend.fadeWidth(true, 4f), 1e-6f)
        assertEquals("40%", VideoBlend.percentLabel(0.4f))
        assertEquals("0%", VideoBlend.percentLabel(-3f))
        assertEquals("100%", VideoBlend.percentLabel(1.7f))
    }
}
