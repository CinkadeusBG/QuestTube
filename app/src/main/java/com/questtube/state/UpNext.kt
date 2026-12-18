package com.questtube.state

/**
 * A playlist being played through (P5-4): which loaded page it comes from ([sourceKey], the page's pager),
 * its title, and the video playing now. The order is the page's, read live, so pages loaded later count.
 */
data class PlayQueue(val sourceKey: String, val title: String?, val videoId: String)

/** What plays next or before, from the queue's order or the related list. Pure, so tested on the PC. */
object UpNext {
    /**
     * The next video: the queue's next entry; past the queue's end, or with no queue, the first related
     * video that is not the one playing. Null when there is nothing.
     */
    fun next(queueIds: List<String>?, current: String, related: List<String>): String? {
        if (queueIds != null) {
            val i = queueIds.indexOf(current)
            if (i >= 0) queueIds.getOrNull(i + 1)?.let { return it }
        }
        return related.firstOrNull { it != current }
    }

    /** The queue's previous entry, or null (then previous restarts the video). */
    fun previous(queueIds: List<String>?, current: String): String? {
        val ids = queueIds ?: return null
        val i = ids.indexOf(current)
        return if (i > 0) ids[i - 1] else null
    }

    /** True when the queue's loaded entries are nearly used up, so its next page should load. */
    fun queueNearEnd(queueIds: List<String>, current: String): Boolean {
        val i = queueIds.indexOf(current)
        return i >= 0 && i >= queueIds.size - 3
    }
}
