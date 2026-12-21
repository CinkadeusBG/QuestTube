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
}
