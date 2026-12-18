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
}
