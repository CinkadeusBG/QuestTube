package com.questtube.playback

/**
 * History reporting (P5-8): which span of the video to report as watched at each tick. Pure, so tested on
 * the PC. The tracker ticks every [TICK_MS] of wall time while the video plays.
 *
 * A span is reported only when the position moved forward by about what that much playing explains. A
 * bigger jump, or a step back, was a seek: nothing is reported for it and the next span starts there.
 */
object WatchSpans {
    const val TICK_MS = 10_000L
    /** Extra allowance on top of wall time × speed, for ticks that run late and buffering catching up. */
    private const val SLACK_MS = 3_000L

    data class Span(val fromSeconds: Double, val toSeconds: Double)

    /**
     * The span from [fromMs] to [toMs] if [wallMs] of playing at [speed] explains it, else null (a seek, or
     * no progress).
     */
    fun span(fromMs: Long, toMs: Long, wallMs: Long, speed: Float): Span? {
        val moved = toMs - fromMs
        if (moved <= 0) return null
        if (moved > wallMs * speed + SLACK_MS) return null
        return Span(fromMs / 1000.0, toMs / 1000.0)
    }
}
