package com.questtube.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrabDragTest {
    private val pose = RigPose.DEFAULT
    private val ahead = Aim(0f, 0f)

    private fun moved(r: GrabDrag.Result) = (r as GrabDrag.Result.Move).pose

    @Test fun restingOnGripWithoutTurningDoesNotMoveTheScreen() {
        val g = GrabDrag(deadZoneDegrees = 3f)
        g.update(true, true, ahead, pose)
        assertEquals(GrabDrag.Result.None, g.update(true, true, Aim(2f, 1f), pose))
        assertEquals(GrabDrag.Phase.ARMED, g.phase)
        assertTrue("held: the stick moves the screen", g.holding)
        assertEquals(GrabDrag.Result.None, g.update(false, true, Aim(2f, 1f), pose))
        assertEquals(GrabDrag.Phase.IDLE, g.phase)
    }

    @Test fun pastTheDeadZoneTheScreenFollowsWithoutAJump() {
        val g = GrabDrag(deadZoneDegrees = 3f)
        g.update(true, true, ahead, pose)
        assertEquals(GrabDrag.Result.None, g.update(true, true, Aim(4f, 0f), pose))
        assertEquals(GrabDrag.Phase.DRAGGING, g.phase)
        val p = moved(g.update(true, true, Aim(24f, 10f), pose))
        assertEquals(20f, p.yawDegrees, 1e-4f)
        assertEquals(10f, p.pitchDegrees, 1e-4f)
        assertEquals(pose.distance, p.distance, 1e-4f)
        assertEquals(GrabDrag.Result.Released, g.update(false, true, Aim(24f, 10f), p))
    }

    @Test fun gripPointingElsewhereIsIgnoredUntilReleased() {
        val g = GrabDrag()
        g.update(true, false, ahead, pose)
        // Sweeping onto the screen with grip still down does not start a grab.
        assertEquals(GrabDrag.Result.None, g.update(true, true, Aim(30f, 0f), pose))
        assertFalse(g.holding)
        g.update(false, true, ahead, pose)
        assertEquals(GrabDrag.Phase.IDLE, g.phase)
    }

    @Test fun pitchStaysWithinLimitsAndYawWraps() {
        val g = GrabDrag()
        val start = pose.copy(yawDegrees = 170f)
        g.update(true, true, Aim(170f, 0f), start)
        g.update(true, true, Aim(175f, 0f), start)
        val p = moved(g.update(true, true, Aim(-165f, 80f), start)) // turned 20° on through ±180
        assertEquals(-170f, p.yawDegrees, 1e-3f)
        assertEquals(GrabDrag.MAX_PITCH, p.pitchDegrees, 1e-4f)
    }

    @Test fun distanceChangedByTheStickDuringADragIsKept() {
        val g = GrabDrag()
        g.update(true, true, ahead, pose)
        g.update(true, true, Aim(5f, 0f), pose)
        val p = moved(g.update(true, true, Aim(15f, 0f), pose.copy(distance = 2f)))
        assertEquals(2f, p.distance, 1e-4f)
        assertEquals(10f, p.yawDegrees, 1e-4f)
    }

    @Test fun aimFromDirection() {
        val a = Aim.of(0f, 0f, 1f)
        assertEquals(0f, a.yawDegrees, 1e-4f); assertEquals(0f, a.pitchDegrees, 1e-4f)
        val s = (Math.sqrt(0.5)).toFloat()
        val b = Aim.of(s, 0f, s)
        assertEquals(45f, b.yawDegrees, 1e-3f)
        // The aim agrees with RigPose: aiming at the rig's position from the sphere's centre.
        val p = RigPose(3.5f, 30f, 15f).position()
        val c = Aim.of(p.first / 3.5f, (p.second - RigPose.CENTER_HEIGHT) / 3.5f, p.third / 3.5f)
        assertEquals(30f, c.yawDegrees, 1e-3f); assertEquals(15f, c.pitchDegrees, 1e-3f)
    }

    @Test fun rayHitsTheScreenOnlyWhenPointingAtIt() {
        val hw = ScreenPlacement.WIDTH_METERS / 2; val hh = ScreenPlacement.HEIGHT_METERS / 2
        val h = RigPose.CENTER_HEIGHT
        assertTrue(GrabDrag.hitsScreen(0f, h, 0f, 0f, 0f, 1f, pose, hw, hh))
        assertFalse("pointing back", GrabDrag.hitsScreen(0f, h, 0f, 0f, 0f, -1f, pose, hw, hh))
        assertFalse("pointing far right", GrabDrag.hitsScreen(0f, h, 0f, 0.8f, 0f, 0.6f, pose, hw, hh))
        // A screen turned 90° to the side is hit by pointing that way.
        val side = pose.copy(yawDegrees = 90f)
        assertTrue(GrabDrag.hitsScreen(0f, h, 0f, 1f, 0f, 0f, side, hw, hh))
        assertFalse(GrabDrag.hitsScreen(0f, h, 0f, 0f, 0f, 1f, side, hw, hh))
    }

    // ---- Issue #32 ----

    @Test fun aDragStartsByFacingTheScreenToYourHeadAndGoesOnFromThere() {
        val g = GrabDrag(deadZoneDegrees = 3f)
        var asked = 0
        val head: (RigPose) -> RigPose = { asked++; it.recentredOn(0f, 0.5f, 0f) }
        g.update(true, true, ahead, pose, head)
        assertEquals("nothing until the dead zone is passed", 0, asked)
        // Past the dead zone: the screen stays put and turns to face the head.
        val turned = moved(g.update(true, true, Aim(4f, 0f), pose, head))
        assertEquals(pose.recentredOn(0f, 0.5f, 0f), turned)
        val (x0, y0, z0) = pose.position(); val (x1, y1, z1) = turned.position()
        assertEquals(x0, x1, 1e-3f); assertEquals(y0, y1, 1e-3f); assertEquals(z0, z1, 1e-3f)
        // From there the drag travels round the head, one for one with the aim.
        val p = moved(g.update(true, true, Aim(14f, -5f), turned, head))
        assertEquals(turned.yawDegrees + 10f, p.yawDegrees, 1e-3f)
        assertEquals(turned.pitchDegrees - 5f, p.pitchDegrees, 1e-3f)
        assertEquals(0.5f, p.centreY, 1e-4f)
        assertEquals("the head is asked for once a drag, not every frame", 1, asked)
    }

    @Test fun aHeadThatHasNotMovedStartsTheDragWithoutAStep() {
        val g = GrabDrag(deadZoneDegrees = 3f)
        g.update(true, true, ahead, pose) { it }
        assertEquals(GrabDrag.Result.None, g.update(true, true, Aim(4f, 0f), pose) { it })
        assertEquals(GrabDrag.Phase.DRAGGING, g.phase)
    }

    @Test fun theScreenCanBeDraggedHighOverheadForLyingDown() {
        val g = GrabDrag()
        g.update(true, true, ahead, pose)
        g.update(true, true, Aim(0f, 5f), pose)
        val p = moved(g.update(true, true, Aim(0f, 89f), pose))
        assertEquals(GrabDrag.MAX_PITCH, p.pitchDegrees, 1e-4f)
        assertTrue("far enough up to watch lying flat: ${GrabDrag.MAX_PITCH}", GrabDrag.MAX_PITCH >= 75f)
    }

    @Test fun thePointerFindsATiltedScreenWhereItReallyIs() {
        val halfW = 1.6f; val halfH = 0.9f
        // From the sphere's centre toward a point just over the top edge of the screen standing straight.
        fun hit(p: RigPose, y: Float, z: Float): Boolean {
            val len = kotlin.math.sqrt(y * y + z * z)
            return GrabDrag.hitsScreen(0f, RigPose.CENTER_HEIGHT, 0f, 0f, y / len, z / len, p, halfW, halfH)
        }
        assertTrue("straight: within the edge's margin", hit(pose, 0.95f, pose.distance))
        // Tilted to face up by 30 degrees, the top edge has gone back and that ray passes over it.
        val tilted = pose.withTilt(30f)
        assertFalse(hit(tilted, 0.95f, pose.distance))
        // A point on the tilted screen's own upper half is still a hit, and so is its centre.
        assertTrue(hit(tilted, 0.7f * kotlin.math.cos(Math.toRadians(30.0)).toFloat(), pose.distance + 0.7f * 0.5f))
        assertTrue(hit(tilted, 0f, pose.distance))
    }
}
