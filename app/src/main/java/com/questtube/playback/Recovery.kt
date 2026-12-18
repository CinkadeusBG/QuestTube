package com.questtube.playback

/**
 * R29: when to resolve a video again after YouTube refuses its stream with 403 mid-video.
 *
 * Seen on the headset (STATUS, 17 Dec 2026): after an early forward seek, the part just past the first
 * minute was refused, and a lookup made straight away was refused at the same spot 4 s later. Fresh starts
 * made well after the first minute always played on. So the one new lookup waits until
 * [MIN_SINCE_START_MS] after the video started.
 */
object Recovery {
    const val MIN_SINCE_START_MS = 65_000L

    /** How long to wait before the new lookup, given when the video started and the time now. */
    fun delayMs(startedAtMs: Long, nowMs: Long): Long = (startedAtMs + MIN_SINCE_START_MS - nowMs).coerceAtLeast(0)
}
