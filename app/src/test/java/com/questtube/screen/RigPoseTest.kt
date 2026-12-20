package com.questtube.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RigPoseTest {
    private val eps = 1e-4f

    @Test fun defaultIsStraightAhead() {
        val (x, y, z) = RigPose.DEFAULT.position()
        assertEquals(0f, x, eps); assertEquals(ScreenPlacement.CENTER_HEIGHT_METERS, y, eps); assertEquals(ScreenPlacement.DISTANCE_METERS, z, eps)
    }

    @Test fun distanceIsClampedToTheLimits() {
        assertEquals(RigPose.MIN_DISTANCE, RigPose.DEFAULT.withDistance(0.2f).distance, eps)
        assertEquals(RigPose.MAX_DISTANCE, RigPose.DEFAULT.withDistance(50f).distance, eps)
    }

    @Test fun yawAndPitchKeepTheDistance() {
        val (x, y, z) = RigPose(4f, 30f, 10f).position()
        val dy = y - RigPose.CENTER_HEIGHT
        assertEquals(4f, kotlin.math.sqrt(x * x + dy * dy + z * z), eps)
    }

    @Test fun pullingBackBringsTheScreenCloser() {
        val m = DistanceMotion()
        var d = 3.5f
        repeat(60) { d = m.step(d, -1, 16) }
        assertTrue(d < 3.5f)
    }

    @Test fun pushingForwardSendsItAway() {
        val m = DistanceMotion()
        var d = 3.5f
        repeat(60) { d = m.step(d, 1, 16) }
        assertTrue(d > 3.5f)
    }

    @Test fun speedEasesIn() {
        val m = DistanceMotion()
        val first = m.step(3f, 1, 16) - 3f
        repeat(40) { m.step(3f, 1, 16) }
        val later = m.step(3f, 1, 16) - 3f
        assertTrue("first $first later $later", later > first * 5)
    }

    @Test fun releaseStopsAndResetsTheEase() {
        val m = DistanceMotion()
        repeat(40) { m.step(3f, 1, 16) }
        assertEquals(3f, m.step(3f, 0, 16), eps)
        val again = m.step(3f, 1, 16) - 3f
        assertTrue(again < 0.01f)
    }

    @Test fun neverPassesTheLimits() {
        val m = DistanceMotion()
        var d = 7.9f
        repeat(500) { d = m.step(d, 1, 16) }
        assertEquals(RigPose.MAX_DISTANCE, d, eps)
    }

    // ---- Issue #32: the screen faces your head, wherever it is ----

    private fun assertSamePlace(a: RigPose, b: RigPose) {
        val (ax, ay, az) = a.position(); val (bx, by, bz) = b.position()
        assertEquals(ax, bx, 1e-3f); assertEquals(ay, by, 1e-3f); assertEquals(az, bz, 1e-3f)
    }

    @Test fun recentringOnTheHeadLeavesTheScreenWhereItIs() {
        val before = RigPose(4f, 25f, 10f)
        val after = before.recentredOn(0.3f, 0.45f, -0.2f)
        assertSamePlace(before, after)
        assertEquals(0.3f, after.centreX, eps); assertEquals(0.45f, after.centreY, eps); assertEquals(-0.2f, after.centreZ, eps)
    }

    @Test fun lyingDownTheScreenTurnsToLookDownAtYou() {
        // The screen straight ahead, 1.5 m up. Your head on a pillow, 0.5 m up: the screen is above you.
        val after = RigPose.DEFAULT.recentredOn(0f, 0.5f, 0f)
        val expected = Math.toDegrees(kotlin.math.atan2(1.0, ScreenPlacement.DISTANCE_METERS.toDouble())).toFloat()
        assertEquals("raised by about 16 degrees, so it faces down by as much", expected, after.facingPitchDegrees, 1e-3f)
        assertEquals(0f, after.yawDegrees, eps)
        // Before, it faced a point a metre over your head.
        assertEquals(0f, RigPose.DEFAULT.facingPitchDegrees, eps)
    }

    @Test fun theScreenFacesTheNewCentreExactly() {
        val after = RigPose(5f, -40f, 20f).recentredOn(-0.4f, 0.6f, 0.3f)
        val (x, y, z) = after.position()
        // Back along the facing direction for the pose's distance is the centre itself.
        val yaw = Math.toRadians(after.yawDegrees.toDouble()); val pitch = Math.toRadians(after.facingPitchDegrees.toDouble())
        assertEquals(-0.4f, x - after.distance * (kotlin.math.sin(yaw) * kotlin.math.cos(pitch)).toFloat(), 1e-3f)
        assertEquals(0.6f, y - after.distance * kotlin.math.sin(pitch).toFloat(), 1e-3f)
        assertEquals(0.3f, z - after.distance * (kotlin.math.cos(yaw) * kotlin.math.cos(pitch)).toFloat(), 1e-3f)
    }

    @Test fun recentringOnTheSameCentreChangesNothing() {
        val p = RigPose(4f, 25f, 10f, 0.2f, 0.9f, 0.1f, tiltDegrees = 4f)
        val again = p.recentredOn(0.2f, 0.9f, 0.1f)
        assertEquals(p.distance, again.distance, 1e-3f); assertEquals(p.yawDegrees, again.yawDegrees, 1e-3f)
        assertEquals(p.pitchDegrees, again.pitchDegrees, 1e-3f); assertEquals(4f, again.tiltDegrees, eps)
    }

    @Test fun recentringKeepsTheScreenWithinItsLimits() {
        // A head far from where the screen was set: the screen may be no farther than its limit from it.
        val far = RigPose(RigPose.MAX_DISTANCE, 0f, 0f).recentredOn(0f, 1.5f, -3f)
        assertEquals(RigPose.MAX_DISTANCE, far.distance, eps)
        val near = RigPose(RigPose.MIN_DISTANCE, 0f, 0f).recentredOn(0f, 1.5f, 1f)
        assertEquals(RigPose.MIN_DISTANCE, near.distance, eps)
        // Straight overhead has no yaw of its own: the one it had stays.
        val overhead = RigPose(3f, 35f, 0f, centreX = 0f, centreY = 1.5f, centreZ = 0f).let { p ->
            val (x, y, z) = p.position(); p.recentredOn(x, y - 2f, z)
        }
        assertEquals(35f, overhead.yawDegrees, eps)
        assertEquals(GrabDrag.MAX_PITCH, overhead.pitchDegrees, eps)
        // Standing where the screen is gives no direction at all, and no crash.
        val (x, y, z) = RigPose.DEFAULT.position()
        assertEquals(RigPose.MIN_DISTANCE, RigPose.DEFAULT.recentredOn(x, y, z).distance, eps)
    }

    @Test fun theTiltSettingTurnsTheFaceWithoutMovingTheScreen() {
        val p = RigPose(4f, 10f, 20f)
        val up = p.withTilt(6f)
        assertSamePlace(p, up)
        assertEquals("tilted up, it faces less far down", 14f, up.facingPitchDegrees, eps)
        assertEquals(26f, p.withTilt(-6f).facingPitchDegrees, eps)
        assertEquals(RigPose.MAX_TILT, p.withTilt(90f).tiltDegrees, eps)
        assertEquals(-RigPose.MAX_TILT, p.withTilt(-90f).tiltDegrees, eps)
        // A recentre keeps the tilt you chose.
        assertEquals(6f, up.recentredOn(0f, 0.5f, 0f).tiltDegrees, eps)
    }
}
