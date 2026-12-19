package com.questtube.ui

import com.questtube.youtube.feeds.VideoItem

/**
 * Text for a video tile's last line (issue #14). YouTube's "11 months ago" is long enough that, beside the view
 * count, the line wrapped and the one-line limit cut the age off. The age is now YouTube's compact form: 5m, 3h,
 * 1d, 1w, 3mo, 4y. Text this cannot read is kept as it came.
 */
object TileText {
    private val UNITS = mapOf(
        "second" to "s", "minute" to "m", "hour" to "h", "day" to "d", "week" to "w", "month" to "mo", "year" to "y",
    )
    private val AGE = Regex("""(\d+)\s+(second|minute|hour|day|week|month|year)s?\s+ago""", RegexOption.IGNORE_CASE)

    /** "3 months ago", "Streamed 2 weeks ago" and "Premiered 1 day ago" to "3mo", "2w", "1d". */
    fun shortAge(published: String): String {
        val m = AGE.find(published) ?: return published
        return m.groupValues[1] + UNITS.getValue(m.groupValues[2].lowercase())
    }

    /** "381 views · 1d". Either part may be missing. */
    fun meta(item: VideoItem): String =
        listOfNotNull(item.views, item.published?.let(::shortAge)).joinToString(" · ")
}
