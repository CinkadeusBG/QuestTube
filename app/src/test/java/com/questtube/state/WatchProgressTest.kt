package com.questtube.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #37: what a tile's watched mark is made from. */
class WatchProgressTest {
    @Test fun leavingPartWayIsThatPercent() {
        assertEquals(50, WatchProgress.percent(positionMs = 300_000, durationMs = 600_000))
        assertEquals(100, WatchProgress.percent(600_000, 600_000))
        assertEquals("a player can report a hair past the end", 100, WatchProgress.percent(600_400, 600_000))
    }

    @Test fun aLongVideoBarelyStartedStillLeavesAMark() =
        assertEquals("30 s of three hours is under one percent, and still seen", 1, WatchProgress.percent(30_000, 3 * 3_600_000L))

    @Test fun aGlanceLeavesNone() {
        assertNull(WatchProgress.percent(4_900, 600_000))
        assertNull("a video that never started", WatchProgress.percent(0, 600_000))
    }

    @Test fun liveAndUnknownLengthsSayNothing() {
        assertNull(WatchProgress.percent(300_000, 600_000, live = true))
        assertNull(WatchProgress.percent(300_000, -1))
        assertNull(WatchProgress.percent(300_000, 0))
    }

    @Test fun aTileShowsTheLargerOfYouTubesFigureAndOurs() {
        assertEquals(83, WatchProgress.shown(fromYouTube = 83, here = null))
        assertEquals(40, WatchProgress.shown(null, 40))
        assertEquals("watched further here than the list knew", 90, WatchProgress.shown(20, 90))
        assertEquals("watching the start again does not unwatch it", 100, WatchProgress.shown(100, 5))
        assertNull(WatchProgress.shown(null, null))
        assertNull(WatchProgress.shown(0, null))
    }

    @Test fun watchedFromNinetyPercent() {
        assertFalse(WatchProgress.isWatched(89))
        assertTrue(WatchProgress.isWatched(90))
        assertTrue(WatchProgress.isWatched(100))
    }

    // The owner's word, 22 Dec 2026: a video "should resume where the red line left off".
    @Test fun aVideoLeftPartWayResumesThere() {
        assertEquals(300_000, WatchProgress.resumeMs(positionMs = 300_000, durationMs = 600_000))
        assertEquals("well into the credits still resumes", 585_000, WatchProgress.resumeMs(585_000, 600_000))
    }

    @Test fun aVideoWatchedThroughStartsOver() {
        assertEquals(0, WatchProgress.resumeMs(positionMs = 595_000, durationMs = 600_000))
        assertEquals(0, WatchProgress.resumeMs(positionMs = 600_000, durationMs = 600_000))
    }

    @Test fun aTileWithYouTubesPointStartsThere() {
        assertEquals(304_000, WatchProgress.tileResumeMs(resumeSeconds = 304, percent = 29, duration = "17:35"))
    }

    @Test fun aTileWithOnlyABarStartsWhereTheBarEnds() {
        // Watched in this app: YouTube draws the bar but sends no point. 42% of 10:00 is 4:12.
        assertEquals(252_000, WatchProgress.tileResumeMs(resumeSeconds = null, percent = 42, duration = "10:00"))
        assertEquals(2_178_000, WatchProgress.tileResumeMs(null, 55, "1:06:00"))
    }

    @Test fun aShortFullOrUnreadableBarStartsAtTheBeginning() {
        assertEquals("10% is YouTube's shortest bar: it may be seconds", 0, WatchProgress.tileResumeMs(null, 10, "10:00"))
        assertEquals(0, WatchProgress.tileResumeMs(null, 100, "10:00"))
        assertEquals(0, WatchProgress.tileResumeMs(null, null, "10:00"))
        assertEquals(0, WatchProgress.tileResumeMs(null, 42, null))
        assertEquals(0, WatchProgress.tileResumeMs(null, 42, "LIVE"))
        assertEquals("the last seconds start over", 0, WatchProgress.tileResumeMs(null, 99, "5:00"))
    }

    @Test fun clockTextIsRead() {
        assertEquals(754_000L, WatchProgress.clockMs("12:34"))
        assertEquals(3_723_000L, WatchProgress.clockMs("1:02:03"))
        assertNull(WatchProgress.clockMs("12"))
        assertNull(WatchProgress.clockMs("a:bc"))
    }

    @Test fun aGlanceLiveOrUnknownLengthStartsAtTheBeginning() {
        assertEquals(0, WatchProgress.resumeMs(positionMs = 3_000, durationMs = 600_000))
        assertEquals(0, WatchProgress.resumeMs(positionMs = 300_000, durationMs = 600_000, live = true))
        assertEquals(0, WatchProgress.resumeMs(positionMs = 300_000, durationMs = 0))
    }
}
