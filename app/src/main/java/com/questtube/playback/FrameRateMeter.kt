package com.questtube.playback

import kotlin.math.abs

/**
 * A video's frame rate, measured from the times of its first frames. For a file whose container does not
 * state one: Matroska does not, and most films on a media server are Matroska (Phase 10, 21 Dec 2026: a
 * 24-a-second MKV left the display at 90 Hz, because the display rate is chosen from the frame rate).
 *
 * [frame] is called from the player's own thread, [reset] and [fps] from the app's.
 */
class FrameRateMeter(private val frames: Int = FRAMES) {
    private val times = LongArray(frames + 1)
    private var count = 0
    @Volatile var fps: Float? = null
        private set

    @Synchronized fun reset() { count = 0; fps = null }

    /** One frame about to be shown, by its time in the video, in microseconds. */
    @Synchronized fun frame(presentationTimeUs: Long) {
        if (fps != null) return
        // A frame out of step (a seek, a loop back to the start) starts the count again.
        if (count > 0 && presentationTimeUs <= times[count - 1]) count = 0
        times[count++] = presentationTimeUs
        if (count <= frames) return
        fps = rateOf(times)
        // Uneven so far (dropped frames at the start, a jump forward): measure the next run of frames instead.
        if (fps == null) count = 0
    }

    companion object {
        /** Enough frames that a container's whole-millisecond times (Matroska's) still give the rate within 0.3%. */
        const val FRAMES = 30
        /** The rates video is made at. A measured rate close to one of them is that one. */
        val COMMON = floatArrayOf(23.976f, 24f, 25f, 29.97f, 30f, 48f, 50f, 59.94f, 60f, 90f, 100f, 120f)

        /**
         * The rate of frames shown at [timesUs], which rise. Null when the gaps are too uneven to be one steady
         * rate. The rate is the whole span divided by the number of gaps, so rounded times average out.
         */
        fun rateOf(timesUs: LongArray): Float? {
            if (timesUs.size < 3) return null
            val gaps = LongArray(timesUs.size - 1) { timesUs[it + 1] - timesUs[it] }
            val median = gaps.sorted()[gaps.size / 2]
            if (median <= 0) return null
            // Whole-millisecond times make a gap a millisecond long or short, and no more.
            if (gaps.any { abs(it - median) > median / 2 + 1_000 }) return null
            val raw = 1_000_000f * gaps.size / (timesUs.last() - timesUs.first())
            if (raw < 10f || raw > 121f) return null
            val nearest = COMMON.minByOrNull { abs(it - raw) }!!
            return if (abs(nearest - raw) / nearest < 0.01f) nearest else raw
        }
    }
}
