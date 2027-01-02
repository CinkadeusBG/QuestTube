package com.questtube.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransportIdleTest {
    @Test fun staysUntilEightSeconds() {
        val idle = TransportIdle()
        idle.opened(0)
        assertFalse(idle.expired(TransportIdle.IDLE_MS - 1))
        assertTrue(idle.expired(TransportIdle.IDLE_MS))
    }

    @Test fun aHoverRestartsTheWait() {
        val idle = TransportIdle()
        idle.opened(0)
        idle.activity(5_000)
        assertFalse(idle.expired(5_000 + TransportIdle.IDLE_MS - 1))
        assertTrue(idle.expired(5_000 + TransportIdle.IDLE_MS))
    }

    @Test fun aClickRestartsTheWait() {
        val idle = TransportIdle()
        idle.opened(1_000)
        idle.activity(4_000)
        assertFalse(idle.expired(4_000 + TransportIdle.IDLE_MS - 1))
        assertTrue(idle.expired(4_000 + TransportIdle.IDLE_MS))
    }

    @Test fun closedDoesNotExpire() {
        val idle = TransportIdle()
        idle.opened(0)
        idle.closed()
        assertFalse(idle.expired(TransportIdle.IDLE_MS + 1_000))
        assertNull(idle.remainingMs(100))
    }

    @Test fun activityBeforeOpenIsIgnored() {
        val idle = TransportIdle()
        idle.activity(0)
        assertFalse(idle.expired(TransportIdle.IDLE_MS))
    }

    @Test fun remainingCountsDown() {
        val idle = TransportIdle()
        idle.opened(0)
        assertEquals(TransportIdle.IDLE_MS, idle.remainingMs(0))
        assertEquals(3_000L, idle.remainingMs(5_000))
        assertEquals(0L, idle.remainingMs(TransportIdle.IDLE_MS + 50))
    }
}
