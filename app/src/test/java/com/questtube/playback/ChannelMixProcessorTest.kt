package com.questtube.playback

import android.app.Application
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Issue #52: the processor stands aside for anything that is not stereo 16-bit PCM. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChannelMixProcessorTest {
    @Test fun stereo16BitIsActiveAndMixesWhenMonoIsOn() {
        val p = ChannelMixProcessor()
        val format = AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)
        assertEquals(format, p.configure(format))
        assertTrue(p.isActive)
        p.flush(AudioProcessor.StreamMetadata.DEFAULT)
        p.mono = true
        val input = pcm(1000, 0, -800, 0)
        p.queueInput(input)
        assertArrayEquals(shortArrayOf(500, 500, -400, -400), shorts(p.output))
    }

    @Test fun stereo16BitCopiesThroughWhenMonoIsOff() {
        val p = ChannelMixProcessor()
        p.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        p.flush(AudioProcessor.StreamMetadata.DEFAULT)
        p.mono = false
        p.queueInput(pcm(1000, -2000))
        assertArrayEquals(shortArrayOf(1000, -2000), shorts(p.output))
    }

    @Test fun standsAsideForMono51AndNon16Bit() {
        val p = ChannelMixProcessor()
        assertEquals(AudioFormat.NOT_SET, p.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT)))
        assertFalse(p.isActive)
        assertEquals(AudioFormat.NOT_SET, p.configure(AudioFormat(48_000, 6, C.ENCODING_PCM_16BIT)))
        assertFalse(p.isActive)
        assertEquals(AudioFormat.NOT_SET, p.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)))
        assertFalse(p.isActive)
    }

    private fun pcm(vararg samples: Int): ByteBuffer {
        val buf = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        for (s in samples) buf.putShort(s.toShort())
        buf.flip()
        return buf
    }

    private fun shorts(buf: ByteBuffer): ShortArray {
        val out = ShortArray(buf.remaining() / 2)
        buf.asShortBuffer().get(out)
        return out
    }
}
