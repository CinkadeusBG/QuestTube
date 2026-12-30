package com.questtube.playback

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #52: the stereo-to-mono mix, and which inputs the processor takes. */
class ChannelMixTest {
    @Test fun offPassesSamplesThroughUnchanged() {
        val samples = shortArrayOf(1000, -2000, 32767, -32768)
        val copy = samples.copyOf()
        ChannelMix.mix(samples, mono = false)
        assertArrayEquals(copy, samples)
    }

    @Test fun fullScaleDoesNotOverflow() {
        val samples = shortArrayOf(32767, 32767, -32768, -32768)
        ChannelMix.mix(samples, mono = true)
        assertArrayEquals(shortArrayOf(32767, 32767, -32768, -32768), samples)
    }

    @Test fun aSilentSideComesOutInBothEarsHalved() {
        val leftOnly = shortArrayOf(1000, 0, -800, 0)
        ChannelMix.mix(leftOnly, mono = true)
        assertArrayEquals(shortArrayOf(500, 500, -400, -400), leftOnly)

        val rightOnly = shortArrayOf(0, 1000, 0, -800)
        ChannelMix.mix(rightOnly, mono = true)
        assertArrayEquals(shortArrayOf(500, 500, -400, -400), rightOnly)
    }

    @Test fun ordinaryStereoIsAveraged() {
        val samples = shortArrayOf(100, 300, -50, 50)
        ChannelMix.mix(samples, mono = true)
        assertArrayEquals(shortArrayOf(200, 200, 0, 0), samples)
    }

    @Test fun onlyStereo16BitIsHandled() {
        assertTrue(ChannelMix.handles(2, ChannelMix.PCM_16BIT))
        assertFalse("mono file", ChannelMix.handles(1, ChannelMix.PCM_16BIT))
        assertFalse("5.1 file", ChannelMix.handles(6, ChannelMix.PCM_16BIT))
        assertFalse("7.1 file", ChannelMix.handles(8, ChannelMix.PCM_16BIT))
        assertFalse("float stereo", ChannelMix.handles(2, 4))
        assertEquals(2, ChannelMix.PCM_16BIT)
    }
}
