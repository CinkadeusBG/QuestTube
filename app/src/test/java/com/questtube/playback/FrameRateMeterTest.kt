package com.questtube.playback

import com.questtube.display.DisplayRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A Matroska file states no frame rate, so the display rate would not follow a film (found on the headset, 21 Dec 2026). */
class FrameRateMeterTest {
    /** Frame times as a container with whole milliseconds gives them: Matroska's default. */
    private fun millis(fps: Double, count: Int, from: Int = 0) = LongArray(count) { Math.round((from + it) * 1000.0 / fps) * 1000 }
    private fun exact(fps: Double, count: Int) = LongArray(count) { Math.round(it * 1_000_000.0 / fps) }
    private fun measure(times: LongArray) = FrameRateMeter().also { m -> times.forEach(m::frame) }.fps

    @Test fun aFilmsRateIsFoundFromWholeMillisecondTimes() {
        assertEquals(23.976f, measure(millis(24000.0 / 1001, 40))!!, 0.03f)
        assertEquals(25f, measure(millis(25.0, 40))!!, 0f)
        assertEquals(30f, measure(millis(30000.0 / 1001, 40))!!, 0.04f)
        assertEquals(50f, measure(millis(50.0, 40))!!, 0f)
        assertEquals(60f, measure(millis(60000.0 / 1001, 40))!!, 0.07f)
    }

    /** What matters is the display rate chosen from it: the same one the true rate would get. */
    @Test fun theDisplayRateChosenIsTheTrueRates() {
        for (fps in listOf(24000.0 / 1001, 24.0, 25.0, 30000.0 / 1001, 30.0, 48.0, 50.0, 60000.0 / 1001, 60.0)) {
            for (from in listOf(0, 7, 1234)) {
                val measured = measure(millis(fps, 40, from))
                assertEquals("$fps from frame $from measured $measured", DisplayRate.forFrameRate(fps.toFloat()), DisplayRate.forFrameRate(measured))
            }
        }
        assertEquals(72f, DisplayRate.forFrameRate(measure(millis(24000.0 / 1001, 40))))
        assertEquals(100f, DisplayRate.forFrameRate(measure(millis(25.0, 40))))
    }

    @Test fun exactTimesGiveTheExactCommonRate() {
        assertEquals(23.976f, measure(exact(24000.0 / 1001, 40))!!, 0f)
        assertEquals(24f, measure(exact(24.0, 40))!!, 0f)
        assertEquals(59.94f, measure(exact(60000.0 / 1001, 40))!!, 0f)
    }

    @Test fun nothingIsKnownBeforeEnoughFrames() {
        assertNull(measure(millis(24.0, FrameRateMeter.FRAMES)))
        assertEquals(24f, measure(millis(24.0, FrameRateMeter.FRAMES + 1))!!, 0.01f)
    }

    @Test fun aSeekPartWayStartsTheCountAgain() {
        val m = FrameRateMeter()
        millis(24.0, 20, from = 500).forEach(m::frame)
        millis(24.0, 20).forEach(m::frame) // back to the start
        assertNull(m.fps)
        millis(24.0, 20, from = 20).forEach(m::frame)
        assertEquals(24f, m.fps!!, 0.01f)
    }

    @Test fun aJumpForwardIsNotTakenForASlowRate() {
        val m = FrameRateMeter()
        (millis(24.0, 16) + millis(24.0, 15, from = 2400)).forEach(m::frame)
        assertNull(m.fps)
        millis(24.0, 31, from = 2415).forEach(m::frame)
        assertEquals(24f, m.fps!!, 0.01f)
    }

    @Test fun anOddButSteadyRateIsKeptAsMeasured() = assertEquals(15f, measure(exact(15.0, 40))!!, 0.01f)

    @Test fun theRateStaysOnceMeasuredAndResetForgetsIt() {
        val m = FrameRateMeter()
        millis(25.0, 40).forEach(m::frame)
        millis(50.0, 40, from = 400).forEach(m::frame)
        assertEquals(25f, m.fps!!, 0f)
        m.reset()
        assertNull(m.fps)
    }

    @Test fun theDetailsShowTheMeasuredRateWhereTheFileStatedNone() {
        val mkv = FileTracks(listOf(FileTracks.Track("video/avc", true, true, 1920, 816)), emptyList())
        assertEquals("H.264 · 1920×816", mkv.pictureLine())
        assertEquals("H.264 · 1920×816 · 23.976 fps", mkv.withFrameRate(23.976f).pictureLine())
        assertEquals("H.264 · 1920×816", mkv.withFrameRate(null).pictureLine())
        val mp4 = FileTracks(listOf(FileTracks.Track("video/avc", true, true, 1280, 720, 30f)), emptyList())
        assertEquals("H.264 · 1280×720 · 30 fps", mp4.withFrameRate(29.97f).pictureLine())
    }
}
