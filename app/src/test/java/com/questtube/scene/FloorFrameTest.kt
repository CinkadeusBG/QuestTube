package com.questtube.scene

import com.questtube.scene.FloorFrame.Companion.lowestAbove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #19: the floor raised, lowered and tilted. */
class FloorFrameTest {
    private val eps = 1e-4f
    private fun near(e: V3, a: V3) {
        assertEquals("x of $a", e.x, a.x, eps); assertEquals("y of $a", e.y, a.y, eps); assertEquals("z of $a", e.z, a.z, eps)
    }

    private val screen = V3(0f, 1.5f, 3.5f)

    @Test fun levelIsTheRealFloor() {
        val f = FloorFrame.of(screen, FloorAdjust())
        near(V3(0f, 0f, 0f), f.origin)
        near(V3.UP, f.up)
        near(V3(1f, 2f, 3f), f.toLocal(V3(1f, 2f, 3f)))
    }

    @Test fun heightMovesItStraightUp() {
        val f = FloorFrame.of(screen, FloorAdjust(heightMeters = 0.5f))
        near(V3(0f, 0.5f, 0f), f.origin)
        assertEquals(1.0f, f.toLocal(screen).y, eps)
    }

    @Test fun positiveTiltRaisesTheFarSideAndKeepsTheLineUnderTheScreen() {
        val f = FloorFrame.of(screen, FloorAdjust(heightMeters = 0.2f, tiltDegrees = 20f))
        // The point under the screen stays on the floor, at the set height.
        assertEquals(0f, f.toLocal(V3(0f, 0.2f, 3.5f)).y, eps)
        // Beyond the screen the floor is higher; on your side, lower.
        val dirAhead = f.rotate(V3.AHEAD)
        assertTrue("ahead rises: $dirAhead", dirAhead.y > 0.3f)
        assertTrue("under you it drops: ${f.origin}", f.origin.y < 0.2f - 1f)
        // The floor's up leans back toward you.
        assertTrue(f.up.z < 0f)
    }

    @Test fun tiltFollowsTheScreenAround() {
        // Screen off to the right: the floor rises toward the right.
        val f = FloorFrame.of(V3(3.5f, 1.5f, 0f), FloorAdjust(tiltDegrees = 30f))
        val right = f.rotate(V3(1f, 0f, 0f))
        assertTrue(right.y > 0.4f)
        near(V3(0f, 0f, 1f), f.rotate(V3(0f, 0f, 1f))) // the tilt line itself does not move
    }

    @Test fun toLocalUndoesTheTurn() {
        val f = FloorFrame.of(V3(1f, 2f, 3f), FloorAdjust(0.7f, -35f))
        val p = V3(0.3f, 1.1f, -2f)
        near(p, f.rotate(f.toLocal(p)) + f.origin)
    }

    @Test fun lowestPointIsMeasuredFromTheMovedFloor() {
        val level = FloorFrame.of(screen, FloorAdjust())
        // A level, upright 1 m tall screen centred 1.5 m up: its lowest edge is 1 m above the floor.
        assertEquals(1f, level.lowestAbove(screen, V3(1f, 0f, 0f), V3.UP, 2f, 1f), eps)
        val raised = FloorFrame.of(screen, FloorAdjust(heightMeters = 1.2f))
        assertTrue(raised.lowestAbove(screen, V3(1f, 0f, 0f), V3.UP, 2f, 1f) < 0f)
    }

    @Test fun settingsStepAndStayInRange() {
        assertEquals(FloorAdjust(0.3f, 0f), FloorAdjust().raised(3))
        assertEquals(FloorAdjust(-FloorAdjust.MAX_HEIGHT, 0f), FloorAdjust().raised(-100))
        assertEquals(FloorAdjust(0f, -10f), FloorAdjust().tilted(-2))
        assertEquals(FloorAdjust(0f, FloorAdjust.MAX_TILT), FloorAdjust().tilted(100))
        assertEquals("+0.30 m", FloorAdjust().raised(3).heightLabel)
        assertEquals("-10°", FloorAdjust().tilted(-2).tiltLabel)
        assertEquals("0 m", FloorAdjust().heightLabel)
    }

    /** The entity is turned with the SDK's Quaternion; it must turn things the way [FloorFrame.rotate] does. */
    @Test fun sdkQuaternionTurnsTheSameWay() {
        val f = FloorFrame.of(V3(2f, 1f, 3f), FloorAdjust(0.4f, 25f))
        val q = f.quaternion()
        val sdk = com.meta.spatial.core.Quaternion(q[0], q[1], q[2], q[3])
        for (v in listOf(V3(1f, 0f, 0f), V3.UP, V3.AHEAD, V3(0.3f, -2f, 1.5f))) {
            val r = sdk.times(com.meta.spatial.core.Vector3(v.x, v.y, v.z))
            near(f.rotate(v), V3(r.x, r.y, r.z))
        }
    }
}
