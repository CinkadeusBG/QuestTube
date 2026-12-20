package com.questtube.state

/**
 * The sleep timer (issue #29). Not a timer that turns the video off: one that makes sure you have not been
 * asleep for longer than you chose. It counts down under the clock; at zero it goes off (the video pauses, the
 * room flashes, an alarm sounds) and stays going off until the timer's icon is pressed, which starts it again
 * at the same length. Pure, so it is tested on the PC. Times are in milliseconds on one monotonic clock.
 */
data class SleepTimer(
    /** The length last chosen, in minutes: what the dialog offers and what a restart uses. */
    val minutes: Int = DEFAULT_MINUTES,
    val phase: Phase = Phase.OFF,
    /** When a running timer reaches zero. */
    val endsAtMs: Long = 0,
    /** How long the running timer was started for. [minutes] in milliseconds, but for the debug command's seconds. */
    val lengthMs: Long = DEFAULT_MINUTES * 60_000L,
) {
    enum class Phase { OFF, RUNNING, RINGING }

    val running: Boolean get() = phase == Phase.RUNNING
    val ringing: Boolean get() = phase == Phase.RINGING

    /** Start, or start over, for [minutes], kept within what the dialog allows. */
    fun start(minutes: Int, nowMs: Long): SleepTimer = clamp(minutes).let { m -> startFor(m, m * 60_000L, nowMs) }

    /** As [start], for any length: the debug command uses seconds so a check does not take half an hour. */
    fun startFor(minutes: Int, lengthMs: Long, nowMs: Long): SleepTimer =
        SleepTimer(clamp(minutes), Phase.RUNNING, nowMs + lengthMs, lengthMs)

    /** Stop altogether. The length is remembered for next time. */
    fun cancel(): SleepTimer = copy(phase = Phase.OFF)

    /**
     * Call often. A running timer that has reached zero goes off, once. With the headset off ([worn] false) it
     * turns itself off instead: nobody has fallen asleep in a headset that is on a shelf, and an alarm the
     * moment it is next put on would help no one.
     */
    fun tick(nowMs: Long, worn: Boolean = true): SleepTimer = when {
        phase != Phase.RUNNING || nowMs < endsAtMs -> this
        worn -> copy(phase = Phase.RINGING)
        else -> copy(phase = Phase.OFF)
    }

    /** The icon pressed while it goes off: the same length again, from now. Anything else: unchanged. */
    fun restart(nowMs: Long): SleepTimer = if (phase == Phase.RINGING) copy(phase = Phase.RUNNING, endsAtMs = nowMs + lengthMs) else this

    /** Time left on a running timer; nothing when it is off or going off. */
    fun remainingMs(nowMs: Long): Long = if (phase == Phase.RUNNING) (endsAtMs - nowMs).coerceAtLeast(0) else 0

    /** What shows under the clock: the time left, "0:00" while it goes off, nothing when off. */
    fun label(nowMs: Long): String? = when (phase) {
        Phase.OFF -> null
        Phase.RINGING -> format(0)
        Phase.RUNNING -> format(remainingMs(nowMs))
    }

    companion object {
        /** Half an hour: what the owner set on his phone. */
        const val DEFAULT_MINUTES = 30
        const val STEP_MINUTES = 5
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 240

        fun clamp(minutes: Int): Int = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)

        /** The dialog's spinner: one press is five minutes, [direction] -1 or +1, onto the next multiple of five. */
        fun step(minutes: Int, direction: Int): Int {
            val next = if (direction > 0) (Math.floorDiv(minutes, STEP_MINUTES) + 1) * STEP_MINUTES
            else (Math.floorDiv(minutes + STEP_MINUTES - 1, STEP_MINUTES) - 1) * STEP_MINUTES
            return clamp(next)
        }

        /** "29:59", "1:05:00". Rounded up, so a timer just started reads its full length and 0:00 means zero. */
        fun format(remainingMs: Long): String {
            val s = (remainingMs.coerceAtLeast(0) + 999) / 1000
            val h = s / 3600; val m = s % 3600 / 60; val sec = s % 60
            return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
        }
    }
}
