package com.questtube.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchTrailTest {
    @Test fun previousGoesBackOneAtATime() {
        val t = WatchTrail()
        t.chose(null)        // A chosen from a page
        t.chose("A")         // B chosen
        t.chose("B")         // C chosen
        assertEquals("B", t.back("C"))
        assertEquals("A", t.back("B"))
        assertNull(t.back("A"))
    }

    @Test fun nextComesForwardAfterPrevious() {
        val t = WatchTrail()
        t.chose("A"); t.chose("B")          // watching C
        assertEquals("B", t.back("C"))
        assertEquals("C", t.forward("B"))
        assertNull(t.forward("C"))
        assertEquals("B", t.back("C"))      // and back again: the trail is intact
    }

    @Test fun aNewChoiceForgetsWhatWasAhead() {
        val t = WatchTrail()
        t.chose("A"); t.chose("B")          // watching C
        t.back("C")                         // on B, C ahead
        t.chose("B")                        // a new video D chosen from B
        assertNull(t.forward("D"))
        assertEquals("B", t.back("D"))
    }

    @Test fun theSameVideoIsNotRecordedTwiceInARow() {
        val t = WatchTrail()
        t.chose("A"); t.chose("A")
        assertEquals("A", t.back("B"))
        assertNull(t.back("A"))
    }

    @Test fun itKeepsOnlyTheLatestAndClears() {
        val t = WatchTrail(cap = 3)
        for (id in listOf("1", "2", "3", "4", "5")) t.chose(id)
        assertEquals("5", t.back("6"))
        assertEquals("4", t.back("5"))
        assertEquals("3", t.back("4"))
        assertNull(t.back("3"))
        t.chose("x"); t.clear()
        assertNull(t.back("y"))
    }
}
