package com.questtube.input

import com.questtube.input.ControllerIdle.Pose
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerIdleTest {
    private val still = Pose(0.2f, 0.8f, -0.3f, 0f, 0f, -1f)
    private fun at(p: Pose) = mapOf("right" to p)

    /** Feeds [still] every frame from [from] to [to] ms, 90 frames a second. Returns the last answer. */
    private fun ControllerIdle.restFor(from: Long, to: Long, pose: Pose = still): Boolean {
        var v = true
        var t = from
        while (t <= to) { v = update(t, false, at(pose)); t += 11 }
        return v
    }

    @Test fun showsAtFirst() = assertTrue(ControllerIdle().update(0, false, at(still)))

    @Test fun hidesAfterBeingLeftAlone() {
        val idle = ControllerIdle()
        assertTrue(idle.restFor(0, ControllerIdle.IDLE_MS - 20))
        assertFalse(idle.restFor(ControllerIdle.IDLE_MS - 9, ControllerIdle.IDLE_MS + 500))
    }

    @Test fun aPressBringsThemBack() {
        val idle = ControllerIdle()
        assertFalse(idle.restFor(0, 5_000))
        assertTrue(idle.update(5_011, true, at(still)))
        // And they stay for the full wait after the press.
        assertTrue(idle.restFor(5_022, 5_011 + ControllerIdle.IDLE_MS - 20))
    }

    @Test fun holdingAButtonKeepsThemShowing() {
        val idle = ControllerIdle()
        var t = 0L
        while (t < 10_000) { assertTrue(idle.update(t, true, at(still))); t += 11 }
    }

    @Test fun aHandShakingAtRestStaysHidden() {
        val idle = ControllerIdle()
        idle.restFor(0, 5_000)
        // A centimetre and a couple of degrees, back and forth.
        val shaken = still.copy(x = still.x + 0.01f, fx = 0.035f)
        var t = 5_011L
        repeat(300) { assertFalse(idle.update(t, false, at(if (it % 2 == 0) shaken else still))); t += 11 }
    }

    @Test fun movingTheControllerBringsThemBack() {
        val idle = ControllerIdle()
        idle.restFor(0, 5_000)
        assertTrue(idle.update(5_011, false, at(still.copy(y = still.y + 0.05f))))
    }

    @Test fun turningTheControllerBringsThemBack() {
        val idle = ControllerIdle()
        idle.restFor(0, 5_000)
        // About 11 degrees to the side: pointing somewhere else.
        assertTrue(idle.update(5_011, false, at(still.copy(fx = 0.2f, fz = -0.98f))))
    }

    @Test fun theOtherControllerCountsToo() {
        val idle = ControllerIdle()
        val left = Pose(-0.2f, 0.8f, -0.3f, 0f, 0f, -1f)
        var t = 0L
        while (t < 5_000) { idle.update(t, false, mapOf("right" to still, "left" to left)); t += 11 }
        assertFalse(idle.visible)
        assertTrue(idle.update(t, false, mapOf("right" to still, "left" to left.copy(z = -0.4f))))
    }

    @Test fun aControllerPickedUpShowsThem() {
        val idle = ControllerIdle()
        idle.restFor(0, 5_000)
        assertTrue(idle.update(5_011, false, mapOf("right" to still, "left" to still)))
    }

    @Test fun wakeShowsThemAtOnce() {
        val idle = ControllerIdle()
        idle.restFor(0, 5_000)
        idle.wake(5_011)
        assertTrue(idle.visible)
        assertTrue(idle.update(5_022, false, at(still)))
    }
}
