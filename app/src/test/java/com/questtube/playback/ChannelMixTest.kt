package com.questtube.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #52: the mono mix, and when the processor stands aside. */
class ChannelMixTest {
    @Test fun offLeavesSamplesUnchanged() {
        val samples = shortArrayOf(1000, -2000, 32767, -32768)
        val copy = samples.copyOf()
        ChannelMix.mix(samples, samples.size, mono = false)
        assertArrayEquals(copy, samples)
    }

    @Test fun fullScaleStereoDoesNotOverflow() {
        val samples = shortArrayOf(32767, 32767)
        ChannelMix.mix(samples, samples.size, mono = true)
        assertEquals(32767, samples[0].toInt())
        assertEquals(32767, samples[1].toInt())
    }

    @Test fun oneSilentSideComesOutInBothEarsHalved() {
        val samples = shortArrayOf(1000, 0, 0, -800)
        ChannelMix.mix(samples, samples.size, mono = true)
        assertEquals(500, samples[0].toInt())
        assertEquals(500, samples[1].toInt())
        assertEquals(-400, samples[2].toInt())
        assertEquals(-400, samples[3].toInt())
    }

    @Test fun ordinaryStereoAveragesWithoutClipping() {
        val samples = shortArrayOf(1000, 3000)
        ChannelMix.mix(samples, samples.size, mono = true)
        assertEquals(2000, samples[0].toInt())
        assertEquals(2000, samples[1].toInt())
    }

    @Test fun takesStereo16BitOnly() {
        assertTrue(ChannelMix.takes(2, C.ENCODING_PCM_16BIT))
        assertFalse(ChannelMix.takes(1, C.ENCODING_PCM_16BIT))
        assertFalse(ChannelMix.takes(6, C.ENCODING_PCM_16BIT))
        assertFalse(ChannelMix.takes(2, C.ENCODING_PCM_FLOAT))
        assertFalse(ChannelMix.takes(8, C.ENCODING_PCM_16BIT))
    }

    @Test fun processorStandsAsideForMonoMultichannelAndNon16Bit() {
        val processor = MonoProcessor()
        assertEquals(
            AudioProcessor.AudioFormat.NOT_SET,
            processor.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT)),
        )
        processor.reset()
        assertEquals(
            AudioProcessor.AudioFormat.NOT_SET,
            processor.configure(AudioProcessor.AudioFormat(48_000, 6, C.ENCODING_PCM_16BIT)),
        )
        processor.reset()
        assertEquals(
            AudioProcessor.AudioFormat.NOT_SET,
            processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)),
        )
        processor.reset()
        val stereo = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)
        assertEquals(stereo, processor.configure(stereo))
        assertTrue(processor.isActive)
    }
}
