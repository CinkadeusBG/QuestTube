package com.questtube.input

import org.junit.Assert.assertEquals
import org.junit.Test

class BButtonTest {
    private fun run(vararg frames: Pair<Long, Boolean>): List<BButton.Event> {
        val b = BButton()
        return frames.mapNotNull { (t, p) -> b.update(p, t) }
    }

    @Test fun shortPressActsOnRelease() =
        assertEquals(listOf(BButton.Event.PRESS), run(0L to true, 100L to true, 200L to false))

    @Test fun nothingHappensWhileStillDown() = assertEquals(emptyList<BButton.Event>(), run(0L to true, 300L to true))

    @Test fun holdFiresOnceAtHalfASecondAndTheReleaseIsSilent() =
        assertEquals(listOf(BButton.Event.HOLD), run(0L to true, 499L to true, 500L to true, 900L to true, 950L to false))

    @Test fun twoTaps() =
        assertEquals(listOf(BButton.Event.PRESS, BButton.Event.PRESS), run(0L to true, 50L to false, 100L to true, 150L to false))
}
