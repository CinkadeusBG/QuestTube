package com.questtube.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class RecoveryTest {
    @Test fun anEarlyRefusalWaitsOutTheFirstMinute() {
        assertEquals(15_000L, Recovery.delayMs(startedAtMs = 1_000, nowMs = 51_000))
    }

    @Test fun aLateRefusalResolvesAtOnce() {
        assertEquals(0L, Recovery.delayMs(startedAtMs = 1_000, nowMs = 300_000))
    }

    private val heights = listOf(2160, 1440, 1080, 720, 480)

    @Test fun aRefusedVideoFormatFallsToTheNextLowerQuality() {
        assertEquals(720, Recovery.fallbackHeight(heights, currentHeight = 1080, videoItag = 399, refusedItag = 399))
    }

    @Test fun anUnknownRefusedFormatStillFallsBack() {
        assertEquals(1440, Recovery.fallbackHeight(heights, currentHeight = 2160, videoItag = 313, refusedItag = null))
    }

    @Test fun aRefusedAudioFormatDoesNotChangeTheVideo() {
        assertEquals(null, Recovery.fallbackHeight(heights, currentHeight = 1080, videoItag = 399, refusedItag = 251))
    }

    @Test fun theLowestQualityHasNothingToFallTo() {
        assertEquals(null, Recovery.fallbackHeight(heights, currentHeight = 480, videoItag = 397, refusedItag = 397))
    }
}
