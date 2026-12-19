package com.questtube.ui

/** Pure helpers for the transport bar (P5-2), kept apart from Compose so they are tested on the PC. */
object TransportTime {
    /**
     * `m:ss`, or `h:mm:ss` when [totalMs] reaches an hour, so elapsed and total line up while playing.
     * Unknown times (negative) read `--:--`.
     */
    fun label(ms: Long, totalMs: Long = ms): String {
        if (ms < 0) return "--:--"
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (totalMs >= 3_600_000 || h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    /**
     * Live (P5-7): how far behind the live edge still counts as live. The player starts a live stream a few
     * segments back from the newest (YouTube's segments are 5 s), so "at the edge" has some slack.
     */
    const val LIVE_SLACK_MS = 30_000L

    fun atLiveEdge(behindMs: Long): Boolean = behindMs <= LIVE_SLACK_MS

    /** "LIVE" at the edge; otherwise how far behind, as "−1:23". */
    fun liveLabel(behindMs: Long): String = if (atLiveEdge(behindMs)) "LIVE" else "−" + label(behindMs)

    /** How full the bar is at [ms]. */
    fun fraction(ms: Long, durationMs: Long): Float =
        if (durationMs <= 0) 0f else (ms.toFloat() / durationMs).coerceIn(0f, 1f)

    /**
     * The time a drop on the seek bar means: [fraction] of the way through a video [durationMs] long.
     * Null while the length is unknown, when there is nowhere to seek to.
     */
    fun at(fraction: Float, durationMs: Long): Long? =
        if (durationMs <= 0) null else (fraction.coerceIn(0f, 1f).toDouble() * durationMs).toLong()
}
