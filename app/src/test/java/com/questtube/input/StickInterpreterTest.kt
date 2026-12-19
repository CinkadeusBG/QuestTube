package com.questtube.input

import org.junit.Assert.assertEquals
import org.junit.Test

class StickInterpreterTest {
    private val stick = StickInterpreter()
    private fun frame(t: Long, l: Boolean = false, r: Boolean = false, u: Boolean = false, d: Boolean = false) =
        stick.update(l, r, u, d, t)

    @Test fun flickIsOneStep() {
        assertEquals(listOf(StickEvent.Step(1)), frame(0, r = true))
        assertEquals(emptyList<StickEvent>(), frame(100, r = true))
        assertEquals(emptyList<StickEvent>(), frame(200))
        assertEquals(listOf(StickEvent.Step(-1)), frame(300, l = true))
    }

    @Test fun diagonalPushGetsOneAxis() {
        // Both axes in the same frame: sideways wins, depth never fires.
        val events = (0L..2000L step 11).flatMap { frame(it, r = true, u = true) } + frame(2100)
        assert(events.all { it is StickEvent.Step }) { "depth leaked: $events" }
        assertEquals(StickEvent.Step(1), events.first())
    }

    @Test fun firstAxisOwnsUntilCentre() {
        assertEquals(listOf(StickEvent.Depth(-1)), frame(0, d = true))
        // Rolling into a diagonal and then to pure sideways never seeks.
        assertEquals(emptyList<StickEvent>(), frame(50, d = true, l = true))
        assertEquals(listOf(StickEvent.Depth(0)), frame(100, l = true))
        assertEquals(emptyList<StickEvent>(), frame(150, l = true))
        assertEquals(emptyList<StickEvent>(), frame(200))
        // After centre, sideways is free again.
        assertEquals(listOf(StickEvent.Step(-1)), frame(250, l = true))
    }

    @Test fun holdRepeatsFourTimesASecondAfterHalfASecond() {
        var steps = 0
        var t = 0L
        while (t <= 1500) { steps += frame(t, r = true).size; t += 11 }
        // Push at 0, repeats at 500, 750, 1000, 1250, 1500 (frame times are 11 ms apart).
        assertEquals(5, steps)
    }

    @Test fun onlyTheHeldRepeatsAreMarkedAsRepeats() {
        val events = (0L..1100L step 11).flatMap { frame(it, r = true) }.filterIsInstance<StickEvent.Step>()
        // The push, then repeats at 500, 750 and 1000: skipping a Short answers the push alone.
        assertEquals(listOf(false, true, true, true), events.map { it.repeat })
    }
}
