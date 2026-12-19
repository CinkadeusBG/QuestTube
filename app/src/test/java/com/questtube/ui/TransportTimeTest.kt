package com.questtube.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TransportTimeTest {
    @Test fun shortVideosReadMinutesAndSeconds() {
        assertEquals("0:00", TransportTime.label(0, 213_000))
        assertEquals("3:33", TransportTime.label(213_400, 213_400))
        assertEquals("12:05", TransportTime.label(725_000))
    }

    @Test fun longVideosShowHoursSoElapsedAndTotalLineUp() {
        assertEquals("0:00:09", TransportTime.label(9_000, 3_600_000))
        assertEquals("1:02:03", TransportTime.label(3_723_000, 3_723_000))
    }

    @Test fun liveReadsLiveAtTheEdgeAndTimeBehindOtherwise() {
        assertEquals("LIVE", TransportTime.liveLabel(12_000))
        assertEquals("LIVE", TransportTime.liveLabel(TransportTime.LIVE_SLACK_MS))
        assertEquals("−1:23", TransportTime.liveLabel(83_000))
        assertEquals("−1:02:03", TransportTime.liveLabel(3_723_000))
    }

    @Test fun unknownTimeReadsDashes() {
        assertEquals("--:--", TransportTime.label(-1))
    }

    @Test fun theBarFillsWithThePositionClampedToTheVideo() {
        assertEquals(1f, TransportTime.fraction(120_000, 100_000), 0f)
        assertEquals(0.25f, TransportTime.fraction(25_000, 100_000), 1e-6f)
        assertEquals(0f, TransportTime.fraction(5_000, -1), 0f)
    }

    @Test fun aDropOnTheBarIsThatFractionOfTheVideoPlaying() {
        // Issue #17's own numbers: half-way along a 3:08:03 video is 1:34:01, not half of the video before it.
        assertEquals(5_641_500L, TransportTime.at(0.5f, 11_283_000))
        assertEquals(0L, TransportTime.at(0f, 11_283_000))
        assertEquals(11_283_000L, TransportTime.at(1f, 11_283_000))
        assertEquals(11_283_000L, TransportTime.at(1.4f, 11_283_000))
        assertEquals(0L, TransportTime.at(-0.2f, 11_283_000))
    }

    @Test fun aDropWhileTheLengthIsUnknownSeeksNowhere() {
        assertEquals(null, TransportTime.at(0.5f, -1))
        assertEquals(null, TransportTime.at(0.5f, 0))
    }
}
