package com.questtube.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Issue #29: the alarm's sound is made here, not shipped as a file, so its shape is checked here. */
class SleepAlarmToneTest {
    private val pcm = SleepAlarmTone.pattern()
    private val rate = SleepAlarmTone.SAMPLE_RATE

    @Test fun oneRoundIsFourQuickBeepsAndARest() {
        val ms = pcm.size * 1000L / rate
        assertTrue("one round lasts $ms ms", ms in 1200..1700)
    }

    @Test fun itLoopsWithoutAClick() {
        assertEquals(0, pcm.first().toInt())
        assertEquals(0, pcm.last().toInt())
        // The rest at the end is silence.
        assertTrue(pcm.takeLast(rate / 2).all { it.toInt() == 0 })
    }

    @Test fun itIsLoudButStaysUnderFullScale() {
        val peak = pcm.maxOf { abs(it.toInt()) }
        assertTrue("peak $peak", peak > 0.9 * Short.MAX_VALUE && peak < 0.99 * Short.MAX_VALUE)
    }

    @Test fun aBeepIsHalfAsLoudAgainAsTheFirstAlarm() {
        // The owner's word after hearing the first one (a plain tone at 0.8 of full scale): about 50% more.
        // Measured as the level (root mean square) over the middle of each beep, clear of its soft edges.
        val beep = rate * 130 / 1000; val gap = rate * 80 / 1000; val edge = rate * 8 / 1000
        for (n in 0 until 4) {
            val middle = pcm.slice(n * (beep + gap) + edge until n * (beep + gap) + beep - edge)
            val level = Math.sqrt(middle.sumOf { (it / Short.MAX_VALUE.toDouble()).let { v -> v * v } } / middle.size)
            val times = level / SleepAlarmTone.FIRST_LEVEL
            assertTrue("beep $n is $times times the first alarm", times in 1.47..1.53)
        }
    }

    @Test fun thereAreFourBeepsWithSilenceBetween() {
        // Count the runs of sound: stretches where something sounds within every 5 ms.
        val window = rate * 5 / 1000
        var runs = 0
        var sounding = false
        for (start in 0 until pcm.size - window step window) {
            val loud = (start until start + window).any { abs(pcm[it].toInt()) > 1000 }
            if (loud && !sounding) runs++
            sounding = loud
        }
        assertEquals(4, runs)
    }

    @Test fun eachBeepStartsAndEndsGently() {
        // No step from one sample to the next is larger than the driven 1318.5 Hz tone makes as it crosses zero.
        val largest = pcm.toList().zipWithNext { a, b -> abs(b - a) }.max()
        val limit = (2 * Math.PI * 1318.5 / rate * SleepAlarmTone.DRIVE * SleepAlarmTone.PEAK * Short.MAX_VALUE * 1.05).toInt()
        assertTrue("largest step $largest, a click would be far over $limit", largest <= limit)
    }

    @Test fun anotherSampleRateGivesTheSameLength() {
        val half = SleepAlarmTone.pattern(22_050)
        assertEquals(pcm.size / 2.0, half.size.toDouble(), 4.0)
    }
}
