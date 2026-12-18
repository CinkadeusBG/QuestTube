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
}
