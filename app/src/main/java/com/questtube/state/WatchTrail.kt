package com.questtube.state

/**
 * The videos watched in a row in one stay on the player, so Previous can go back to the one before and Next
 * can come forward again (Shorts, where the stick skips). Pure, so it is tested on the PC.
 *
 * [behind] holds what was watched before the current video, the latest last; [ahead] holds what Previous
 * stepped back over, so Next returns to it before asking for something new.
 */
class WatchTrail(private val cap: Int = 50) {
    private val behind = ArrayDeque<String>()
    private val ahead = ArrayDeque<String>()

    /**
     * A video was chosen by any other way than the trail: a tap, Up next, a first Next past what is ahead,
     * the end of a video. [from] is the one just left (null from a page). What was ahead is forgotten.
     */
    fun chose(from: String?) {
        if (from != null && behind.lastOrNull() != from) {
            behind.addLast(from)
            while (behind.size > cap) behind.removeFirst()
        }
        ahead.clear()
    }

    /** Previous: the video before [current], or null when there is none. [current] is kept for Next. */
    fun back(current: String): String? {
        val previous = behind.removeLastOrNull() ?: return null
        ahead.addLast(current)
        return previous
    }

    /** Next after a Previous: the video [back] stepped over, or null when none. */
    fun forward(current: String): String? {
        val next = ahead.removeLastOrNull() ?: return null
        behind.addLast(current)
        return next
    }

    /** Leaving the player: the next stay starts a new trail. */
    fun clear() {
        behind.clear()
        ahead.clear()
    }
}
