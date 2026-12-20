package com.questtube.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #29: the sleep timer's rules, apart from the headset. */
class SleepTimerTest {
    private val min = 60_000L

    @Test fun itStartsOffAtHalfAnHour() {
        val t = SleepTimer()
        assertEquals(SleepTimer.Phase.OFF, t.phase)
        assertEquals(30, t.minutes)
        assertNull("nothing under the clock", t.label(0))
        assertSame("nothing to go off", t, t.tick(100 * min))
    }

    @Test fun startedItCountsDownAndGoesOffAtZero() {
        val t = SleepTimer().start(25, nowMs = 1000)
        assertTrue(t.running)
        assertEquals(25 * min, t.remainingMs(1000))
        assertEquals("25:00", t.label(1000))
        assertEquals("25:00", t.label(1001))
        assertEquals("24:59", t.label(2000))
        assertEquals("0:01", t.label(1000 + 25 * min - 1))
        assertSame("not yet", t, t.tick(1000 + 25 * min - 1))
        val rung = t.tick(1000 + 25 * min)
        assertTrue(rung.ringing)
        assertEquals("0:00", rung.label(1000 + 25 * min + 5000))
        assertSame("it goes off once and stays going off", rung, rung.tick(1000 + 40 * min))
    }

    @Test fun theIconWhileItGoesOffStartsTheSameLengthAgain() {
        val rung = SleepTimer().start(25, 0).tick(25 * min)
        val again = rung.restart(26 * min)
        assertTrue(again.running)
        assertEquals(25, again.minutes)
        assertEquals(25 * min, again.remainingMs(26 * min))
        assertTrue(again.tick(51 * min).ringing)
        // A restart means nothing unless it is going off.
        val running = SleepTimer().start(25, 0)
        assertSame(running, running.restart(5 * min))
        val off = SleepTimer()
        assertSame(off, off.restart(0))
    }

    @Test fun startingAgainWhileItCountsDownStartsOverWithTheNewTime() {
        val t = SleepTimer().start(30, 0).start(10, 20 * min)
        assertEquals(10, t.minutes)
        assertEquals(10 * min, t.remainingMs(20 * min))
        assertFalse(t.tick(29 * min).ringing)
        assertTrue(t.tick(30 * min).ringing)
    }

    @Test fun cancelStopsItAndRemembersTheLength() {
        val t = SleepTimer().start(45, 0).cancel()
        assertEquals(SleepTimer.Phase.OFF, t.phase)
        assertEquals(45, t.minutes)
        assertSame("a cancelled timer never goes off", t, t.tick(100 * min))
        // Cancel also stops one that is going off.
        assertEquals(SleepTimer.Phase.OFF, SleepTimer().start(5, 0).tick(5 * min).cancel().phase)
    }

    @Test fun theSpinnerMovesInFives() {
        assertEquals(35, SleepTimer.step(30, 1))
        assertEquals(25, SleepTimer.step(30, -1))
        // A time between fives goes to the next five that way.
        assertEquals(30, SleepTimer.step(27, 1))
        assertEquals(25, SleepTimer.step(27, -1))
        // It stops at the ends.
        assertEquals(SleepTimer.MIN_MINUTES, SleepTimer.step(SleepTimer.MIN_MINUTES, -1))
        assertEquals(SleepTimer.MAX_MINUTES, SleepTimer.step(SleepTimer.MAX_MINUTES, 1))
        assertEquals(5, SleepTimer.STEP_MINUTES)
        // The owner's 25 and 30 minutes are both on the steps from the default.
        assertEquals(25, SleepTimer.step(SleepTimer.DEFAULT_MINUTES, -1))
    }

    @Test fun aTimeOutsideWhatTheDialogAllowsIsBroughtInside() {
        assertEquals(SleepTimer.MIN_MINUTES, SleepTimer().start(0, 0).minutes)
        assertEquals(SleepTimer.MAX_MINUTES, SleepTimer().start(10_000, 0).minutes)
        assertEquals(SleepTimer.MAX_MINUTES * min, SleepTimer().start(10_000, 0).remainingMs(0))
    }

    @Test fun aTimerThatRunsOutWithTheHeadsetOffTurnsItselfOffQuietly() {
        val t = SleepTimer().start(30, 0)
        // Still counting down: taking the headset off changes nothing.
        assertSame(t, t.tick(10 * min, worn = false))
        // Run out while it was off: no alarm when it is put back on, and the length is kept for next time.
        val after = t.tick(9 * 60 * min, worn = false)
        assertEquals(SleepTimer.Phase.OFF, after.phase)
        assertEquals(30, after.minutes)
        assertSame(after, after.tick(10 * 60 * min))
        // One already going off when the headset came off still wants its icon.
        val rung = t.tick(30 * min)
        assertSame(rung, rung.tick(31 * min, worn = false))
    }

    @Test fun longTimesShowTheirHours() {
        assertEquals("1:05:00", SleepTimer.format(65 * min))
        assertEquals("4:00:00", SleepTimer.format(240 * min))
        assertEquals("59:59", SleepTimer.format(60 * min - 1000))
        assertEquals("0:00", SleepTimer.format(0))
        assertEquals("0:00", SleepTimer.format(-500))
    }

    @Test fun aShortTimerForChecksKeepsTheChosenMinutesForTheDialog() {
        val t = SleepTimer(minutes = 25).startFor(25, 10_000, nowMs = 0)
        assertEquals(25, t.minutes)
        assertEquals("0:10", t.label(0))
        val again = t.tick(10_000).restart(12_000)
        assertEquals("the restart is as long as the one that went off", 10_000, again.remainingMs(12_000))
    }
}
