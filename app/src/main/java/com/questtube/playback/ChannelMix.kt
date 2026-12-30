package com.questtube.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Issue #52: mix stereo 16-bit PCM so both ears hear the same sound. Pure, so the mix is tested on the PC.
 *
 * On, each ear gets `(L + R) / 2`. Halving cannot clip. A one-sided sound comes out in both ears, halved.
 * Off, samples pass through unchanged.
 */
object ChannelMix {
    /** Android's `ENCODING_PCM_16BIT`. Kept as a number so the mix stays free of Android in tests. */
    const val PCM_16BIT = 2

    /** True when this processor takes the input: stereo 16-bit PCM only. Anything else is left untouched. */
    fun handles(channelCount: Int, encoding: Int): Boolean =
        channelCount == 2 && encoding == PCM_16BIT

    /**
     * Mixes interleaved 16-bit stereo [samples] in place when [mono] is on. [samples] is L, R, L, R, …
     * An odd leftover sample, if any, is left as it is.
     */
    fun mix(samples: ShortArray, mono: Boolean) {
        if (!mono) return
        var i = 0
        while (i + 1 < samples.size) {
            val mixed = ((samples[i].toInt() + samples[i + 1].toInt()) / 2).toShort()
            samples[i] = mixed
            samples[i + 1] = mixed
            i += 2
        }
    }
}

/**
 * Sits in the player's audio sink. Stays active for stereo 16-bit input even when Mono is off, copying
 * samples through, so turning Mono on or off never needs the sink reconfigured or flushed. [mono] is set
 * from the main thread and read on the playback thread.
 */
@OptIn(UnstableApi::class)
class ChannelMixProcessor : BaseAudioProcessor() {
    @Volatile var mono: Boolean = false

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (ChannelMix.handles(inputAudioFormat.channelCount, inputAudioFormat.encoding)) inputAudioFormat
        else AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val output = replaceOutputBuffer(remaining)
        if (!mono) {
            output.put(inputBuffer)
        } else {
            val even = remaining - remaining % 2
            val samples = ShortArray(even / 2)
            val start = inputBuffer.position()
            inputBuffer.asShortBuffer().get(samples)
            ChannelMix.mix(samples, mono = true)
            output.asShortBuffer().put(samples)
            inputBuffer.position(start + even)
            output.position(even)
            if (inputBuffer.hasRemaining()) output.put(inputBuffer)
        }
        output.flip()
    }
}
