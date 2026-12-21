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
}
