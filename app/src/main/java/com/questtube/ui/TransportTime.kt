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

    /** How full the bar is at [ms]. */
    fun fraction(ms: Long, durationMs: Long): Float =
        if (durationMs <= 0) 0f else (ms.toFloat() / durationMs).coerceIn(0f, 1f)
}
