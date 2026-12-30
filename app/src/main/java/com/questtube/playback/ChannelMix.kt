package com.questtube.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Issue #52: some videos put all the sound on one side, which is disorienting in VR. Mono mixes each
 * stereo frame to `(L + R) / 2` in both ears, so a one-sided sound is heard in both whichever side it
 * was on. Halving cannot clip. Off, samples pass through.
 *
 * The mix itself is pure, so it is tested on the PC. [MonoProcessor] is the sink stage that applies it.
 */
object ChannelMix {
    /** True when this processor rewrites the sound: stereo 16-bit PCM only. Anything else passes through. */
    fun takes(channelCount: Int, encoding: Int): Boolean =
        channelCount == 2 && encoding == C.ENCODING_PCM_16BIT

    /**
     * Mixes interleaved 16-bit stereo [samples] in place. [count] is the number of shorts (even). When
     * [mono] is false the samples are left as they are.
     */
    fun mix(samples: ShortArray, count: Int, mono: Boolean) {
        if (!mono) return
        var i = 0
        val end = count - (count % 2)
        while (i < end) {
            val mixed = ((samples[i].toInt() + samples[i + 1].toInt()) / 2).toShort()
            samples[i] = mixed
            samples[i + 1] = mixed
            i += 2
        }
    }
}

/**
 * Sits in the player's audio sink. Stays active for stereo 16-bit input even when Mono is off, copying
 * samples through, so a press never needs the sink reconfigured or flushed. [mono] is set from the main
 * thread and read on the playback thread.
 */
@OptIn(UnstableApi::class)
class MonoProcessor : BaseAudioProcessor() {
    @Volatile var mono: Boolean = false

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (ChannelMix.takes(inputAudioFormat.channelCount, inputAudioFormat.encoding)) inputAudioFormat
        else AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val output = replaceOutputBuffer(remaining)
        if (!mono) {
            output.put(inputBuffer)
        } else {
            val input = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            output.order(ByteOrder.LITTLE_ENDIAN)
            while (input.remaining() >= 4) {
                val mixed = ((input.short.toInt() + input.short.toInt()) / 2).toShort()
                output.putShort(mixed)
                output.putShort(mixed)
            }
            // A leftover odd byte, if a buffer is ever not a whole number of frames: copy it through.
            if (input.hasRemaining()) output.put(input)
        }
        output.flip()
    }
}
