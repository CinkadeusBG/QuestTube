package com.questtube.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoFitTest {
    @Test fun sixteenByNineFillsTheBox() = assertEquals(VideoFit.Fit(1f, 1f), VideoFit.fit(1920, 1080))

    @Test fun narrowerKeepsFullHeight() {
        val f = VideoFit.fit(3552, 2160) // the not-16:9 test video
        assertEquals(1f, f.y, 0f)
        assertEquals(3552f / 2160f / (16f / 9f), f.x, 1e-4f)
    }

    @Test fun widerKeepsFullWidth() {
        val f = VideoFit.fit(2560, 1080) // 21:9
        assertEquals(1f, f.x, 0f)
        assertEquals((16f / 9f) / (2560f / 1080f), f.y, 1e-4f)
    }

    @Test fun pixelRatioCounts() = assertEquals(VideoFit.Fit(1f, 1f), VideoFit.fit(1440, 1080, 4f / 3f))
}
