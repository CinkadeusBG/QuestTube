package com.questtube.state

/**
 * How much of a video has been watched, for the mark on its tiles (issue #37). YouTube sends its own figure
 * with each tile, but a list on screen was loaded before the video you just left was played, so the app also
 * keeps what was watched here since it started. A tile shows the larger of the two. Pure, so it is tested on
 * the PC.
 */
object WatchProgress {
    /** From here on a video counts as watched: credits and outros are rarely sat through. */
    const val WATCHED_PERCENT = 90

    /** Less than this of a video is a glance, not a watch, and leaves no mark. */
    const val GLANCE_MS = 5_000L

    /**
     * The percent watched when a video is left at [positionMs] of [durationMs], 1 to 100. Null when that says
     * nothing: a live stream, a length not known, or only a glance.
     */
    fun percent(positionMs: Long, durationMs: Long, live: Boolean = false): Int? {
        if (live || durationMs <= 0 || positionMs < GLANCE_MS) return null
        return (positionMs * 100 / durationMs).toInt().coerceIn(1, 100)
    }

    /** What a tile shows: the larger of YouTube's figure and what was watched here, or null for no mark. */
    fun shown(fromYouTube: Int?, here: Int?): Int? =
        listOfNotNull(fromYouTube, here).maxOrNull()?.coerceIn(0, 100)?.takeIf { it > 0 }

    fun isWatched(percent: Int): Boolean = percent >= WATCHED_PERCENT

    /** Left this close to the end, a video has been watched through: it starts over, as YouTube's do. */
    const val END_MS = 10_000L

    /**
     * Where a video left at [positionMs] of [durationMs] starts when played again (the owner's word, 22 Dec
     * 2026: it should "resume where the red line left off"). 0, the beginning, for a glance, the last
     * [END_MS], a live stream or a length not known.
     */
    fun resumeMs(positionMs: Long, durationMs: Long, live: Boolean = false): Long =
        if (live || durationMs <= 0 || positionMs < GLANCE_MS || positionMs >= durationMs - END_MS) 0 else positionMs

    /** YouTube never draws a bar shorter than this (seen in captures: 2 s of a 336 s video shows 10%). */
    const val SHORTEST_BAR = 10

    /**
     * Where a tile's video starts, in ms. YouTube's own point when the tile sends one ([resumeSeconds], its
     * `startTimeSeconds`). Videos watched in this app show a bar but come with no such point (seen 22 Dec
     * 2026 on Home), so without one the start is worked out from the bar ([percent]) and the tile's length
     * ([duration], "12:34" or "1:02:03"). A bar of [SHORTEST_BAR] or less could mean a few seconds, so it starts
     * at the beginning rather than skip what was never seen; so do a full bar and a length not known.
     */
    fun tileResumeMs(resumeSeconds: Int?, percent: Int?, duration: String?): Long {
        if (resumeSeconds != null && resumeSeconds > 0) return resumeSeconds * 1000L
        if (percent == null || percent <= SHORTEST_BAR || percent >= 100) return 0
        val lengthMs = clockMs(duration) ?: return 0
        return resumeMs(lengthMs * percent / 100, lengthMs)
    }

    /** "12:34" or "1:02:03" in ms; null for anything else. */
    fun clockMs(text: String?): Long? {
        val parts = text?.trim()?.split(':')?.takeIf { it.size in 2..3 } ?: return null
        var seconds = 0L
        for (p in parts) seconds = seconds * 60 + (p.toLongOrNull()?.takeIf { it >= 0 } ?: return null)
        return seconds * 1000
    }
}
