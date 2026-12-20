package com.questtube.playback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.questtube.QuestLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * The sleep timer's sound (issue #29), made here so the app carries no sound file: four short beeps and a
 * rest, over and over. Pure, so its shape is tested on the PC.
 */
object SleepAlarmTone {
    const val SAMPLE_RATE = 44_100
    /** Two notes a fifth apart, taken in turn: harder to sleep through than one. */
    private val NOTES = doubleArrayOf(880.0, 1318.5, 880.0, 1318.5)
    private const val BEEP_MS = 130
    private const val GAP_MS = 80
    private const val REST_MS = 620
    /** Each beep rises and falls over this long, so it does not click. */
    private const val EDGE_MS = 8
    /** Of full scale: as high as the samples go, just short of the top. */
    const val PEAK = 0.95
    /**
     * How hard each note is pushed into that ceiling. A plain tone cannot get louder than full scale, and the
     * first alarm (a plain tone at 0.8) was already near it; the owner asked for about half as loud again.
     * So the tone is driven past the ceiling and flattened there, which packs more sound under the same
     * peak: at 2.2 a beep carries 1.5 times the first alarm's level. The flattening also adds overtones
     * around 3 to 4 kHz, where hearing is keenest, so it sounds harsher as well as louder.
     */
    const val DRIVE = 2.2
    /** The first alarm's level (a plain tone at 0.8 of full scale), which [DRIVE] is measured against. */
    const val FIRST_LEVEL = 0.8 * 0.7071067811865476

    /** One round of the pattern, 16-bit mono. It begins and ends in silence, so it loops without a click. */
    fun pattern(rate: Int = SAMPLE_RATE): ShortArray {
        fun samples(ms: Int) = rate * ms / 1000
        val beep = samples(BEEP_MS); val gap = samples(GAP_MS); val edge = samples(EDGE_MS)
        val out = ShortArray(NOTES.size * (beep + gap) + samples(REST_MS))
        for ((n, hz) in NOTES.withIndex()) {
            val start = n * (beep + gap)
            for (i in 0 until beep) {
                val envelope = minOf(1.0, i / edge.toDouble(), (beep - 1 - i) / edge.toDouble())
                val wave = (sin(2 * PI * hz * i / rate) * DRIVE).coerceIn(-1.0, 1.0)
                out[start + i] = (wave * envelope * PEAK * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out
    }
}

/**
 * Plays [SleepAlarmTone] until stopped. It starts under full volume and rises over [RAMP_MS], so it wakes
 * without a jolt. Played as an alarm: on the Quest that follows the headset's volume and is never silent
 * (the alarm volume's lowest step is 1, `dumpsys audio`, 20 Dec 2026).
 */
class SleepAlarm(private val scope: CoroutineScope) {
    private val tag = QuestLog.tag("Sleep")
    private var track: AudioTrack? = null
    private var ramp: Job? = null

    val playing: Boolean get() = track != null

    fun start() {
        if (track != null) return
        val pcm = SleepAlarmTone.pattern()
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SleepAlarmTone.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
                .apply {
                    write(pcm, 0, pcm.size)
                    setLoopPoints(0, pcm.size, -1)
                    setVolume(START_VOLUME)
                    play()
                }
        } catch (e: Exception) {
            // No sound is not a reason to lose the rest of the alarm: the pause, the flash and the icon go on.
            Log.w(tag, "alarm sound did not start: ${e.javaClass.simpleName}")
            return
        }
        track = t
        Log.i(tag, "alarm sound started")
        ramp = scope.launch {
            val steps = 20
            for (i in 1..steps) {
                delay(RAMP_MS / steps)
                runCatching { t.setVolume(START_VOLUME + (1f - START_VOLUME) * i / steps) }
            }
        }
    }

    fun stop() {
        ramp?.cancel()
        ramp = null
        val t = track ?: return
        track = null
        runCatching { t.pause(); t.flush() }
        runCatching { t.release() }
        Log.i(tag, "alarm sound stopped")
    }

    private companion object {
        const val START_VOLUME = 0.35f
        const val RAMP_MS = 12_000L
    }
}
