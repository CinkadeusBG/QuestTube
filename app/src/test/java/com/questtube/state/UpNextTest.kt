package com.questtube.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpNextTest {
    private val playlist = listOf("a", "b", "c")
    private val related = listOf("x", "y")

    @Test fun aPlaylistPlaysInOrder() {
        assertEquals("b", UpNext.next(playlist, "a", related))
        assertEquals("a", UpNext.previous(playlist, "b"))
    }

    @Test fun pastThePlaylistsEndRelatedFollows() {
        assertEquals("x", UpNext.next(playlist, "c", related))
        assertNull(UpNext.previous(playlist, "a"))
    }

    @Test fun withoutAPlaylistTheFirstRelatedThatIsNotThisVideo() {
        assertEquals("y", UpNext.next(null, "x", related))
        assertNull(UpNext.next(null, "x", listOf("x")))
        assertNull(UpNext.previous(null, "x"))
    }

    @Test fun theQueuesNextPageLoadsNearItsEnd() {
        assertFalse(UpNext.queueNearEnd(listOf("a", "b", "c", "d", "e"), "a"))
        assertTrue(UpNext.queueNearEnd(listOf("a", "b", "c", "d", "e"), "c"))
    }
}
