package com.questtube.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoBlendTest {
    @Test fun offHasNoFade() {
        assertEquals(0f, VideoBlend.fadeUv(false, 1f), 0f)
        assertEquals(1f, VideoBlend.alpha(0f, 0.5f, 0f, 16f / 9f), 0f)
    }

    @Test fun theSliderRunsFromALittleFadeToAWideOne() {
        assertEquals(VideoBlend.MIN_FADE, VideoBlend.fadeUv(true, 0f), 1e-6f)
        assertEquals(VideoBlend.MAX_FADE, VideoBlend.fadeUv(true, 1f), 1e-6f)
        assertTrue(VideoBlend.fadeUv(true, 0.4f) > VideoBlend.MIN_FADE)
        assertTrue(VideoBlend.fadeUv(true, 0.4f) < VideoBlend.MAX_FADE)
    }

    @Test fun theMiddleStaysSolidAndTheRimGoes() {
        val fade = VideoBlend.fadeUv(true, 0.4f)
        val aspect = 16f / 9f
        assertEquals(1f, VideoBlend.alpha(0.5f, 0.5f, fade, aspect), 1e-5f)
        assertEquals(0f, VideoBlend.alpha(0f, 0.5f, fade, aspect), 1e-5f)
        assertEquals(0f, VideoBlend.alpha(0.5f, 0f, fade, aspect), 1e-5f)
        val mid = VideoBlend.alpha(fade / aspect * 0.5f, 0.5f, fade, aspect)
        assertTrue("halfway through the fade: $mid", mid > 0.2f && mid < 0.8f)
    }

    @Test fun aWidePictureFadesTheSameWidthOnEverySide() {
        val fade = 0.1f
        val aspect = 16f / 9f
        // The same share of the short side in from the left and from the bottom.
        val fromLeft = VideoBlend.alpha(fade / aspect, 0.5f, fade, aspect)
        val fromBottom = VideoBlend.alpha(0.5f, fade, fade, aspect)
        assertEquals(fromLeft, fromBottom, 1e-5f)
        assertEquals(1f, fromLeft, 1e-5f)
    }

    @Test fun amountIsClamped() {
        assertEquals(0f, VideoBlend.clampAmount(-1f), 0f)
        assertEquals(1f, VideoBlend.clampAmount(2f), 0f)
        assertEquals(VideoBlend.DEFAULT_AMOUNT, VideoBlend.clampAmount(VideoBlend.DEFAULT_AMOUNT), 0f)
    }
}
