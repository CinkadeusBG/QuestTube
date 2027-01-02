package com.questtube.input

/**
 * Issue #60: the progress bar and top nav, opened with the trigger while the menus are hidden, hide
 * again after [idleMs] with no click and no hover. Pure: [opened] starts the wait, [activity] restarts
 * it, [expired] says when the wait is over.
 */
class TransportIdle(private val idleMs: Long = IDLE_MS) {
    private var lastActiveMs: Long? = null

    /** The trigger showed the bars. The wait starts now. */
    fun opened(nowMs: Long) {
        lastActiveMs = nowMs
    }

    /** A click, or the pointer resting on the bars. Ignored when the bars were not opened this way. */
    fun activity(nowMs: Long) {
        if (lastActiveMs != null) lastActiveMs = nowMs
    }

    /** True once the bars have been left alone for [idleMs]. False when they were not opened this way. */
    fun expired(nowMs: Long): Boolean {
        val last = lastActiveMs ?: return false
        return nowMs - last >= idleMs
    }

    /** The bars hid, by the trigger, by B, or by this timeout. */
    fun closed() {
        lastActiveMs = null
    }

    /** Milliseconds left before [expired], or null when the wait is not running. */
    fun remainingMs(nowMs: Long): Long? {
        val last = lastActiveMs ?: return null
        return (idleMs - (nowMs - last)).coerceAtLeast(0)
    }

    companion object {
        /** How long the bars stay after the last click or hover (issue #60). */
        const val IDLE_MS = 8_000L
    }
}
