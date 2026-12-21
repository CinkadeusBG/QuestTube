package com.questtube.youtube.feeds

import com.questtube.youtube.streams.ProjectionShape
import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * How YouTube orders search results (issue #36). YouTube cut its own list to these in early 2026: YouTube.js
 * `protos/misc/params.proto`, `SearchFilter.Prioritize`, read 21 Dec 2026 (changed there 8 Feb 2026, "Update
 * search filters to match YouTube changes"). The older orders, by upload date and by rating, are gone from it.
 */
enum class SearchSort(val label: String, internal val wire: Int) {
    RELEVANCE("Relevance", 0),
    POPULARITY("Popularity", 3),
}

/**
 * One kind of video to keep in search results. All but [FLAT] are YouTube's own "features" filters, by their
 * field numbers in `SearchFilter.Filters` (same source as [SearchSort]). YouTube has no filter for ordinary
 * flat video, so [FLAT] is ours: the results are asked for unfiltered and the VR180 and 360° ones, known by
 * their tiles' badges, are left out.
 */
enum class SearchFormat(val label: String, internal val field: Int?) {
    ANY("All", null),
    FLAT("2D", null),
    VR180("VR180", 26),
    SPHERE_360("360°", 15),
    THREE_D("3D", 7),
    LIVE("Live", 8),
    UHD_4K("4K", 14),
    HDR("HDR", 25),
}

/** When the video was uploaded. `SearchFilter.Filters.UploadDate`; "last hour" (1) is gone from YouTube's list. */
enum class SearchUploaded(val label: String, internal val wire: Int) {
    ANY("Any time", 0),
    TODAY("Today", 2),
    WEEK("This week", 3),
    MONTH("This month", 4),
    YEAR("This year", 5),
}

/** What to search for, beyond the words. The default asks YouTube for exactly what it sends unasked. */
data class SearchFilters(
    val sort: SearchSort = SearchSort.RELEVANCE,
    val format: SearchFormat = SearchFormat.ANY,
    val uploaded: SearchUploaded = SearchUploaded.ANY,
) {
    val isDefault: Boolean get() = this == NONE

    /**
     * The search request's `params`: the `SearchFilter` protobuf message, base64, then URL-encoded, as
     * YouTube.js `Innertube.search` sends it. Null when nothing is asked for, so a plain search is the same
     * request as before.
     */
    val params: String?
        get() {
            val inner = ByteArrayOutputStream()
            if (uploaded.wire != 0) inner.field(1, uploaded.wire)
            format.field?.let { inner.field(it, 1) }
            val out = ByteArrayOutputStream()
            if (sort.wire != 0) out.field(1, sort.wire)
            if (inner.size() > 0) {
                out.varint((2 shl 3) or LENGTH_DELIMITED)
                out.varint(inner.size())
                out.write(inner.toByteArray())
            }
            if (out.size() == 0) return null
            return java.net.URLEncoder.encode(Base64.getEncoder().encodeToString(out.toByteArray()), Charsets.UTF_8)
        }

    /** Whether a result stays on the page. Only [SearchFormat.FLAT] takes anything out here. */
    fun keeps(item: FeedItem): Boolean =
        format != SearchFormat.FLAT || (item is VideoItem && item.immersive == ProjectionShape.FLAT)

    /** Short and stable, for a page's key and the log: "relevance/any/any". */
    val key: String get() = "${sort.name}/${format.name}/${uploaded.name}".lowercase()

    companion object {
        val NONE = SearchFilters()
        private const val LENGTH_DELIMITED = 2

        private fun ByteArrayOutputStream.varint(value: Int) {
            var v = value
            while (v >= 0x80) { write((v and 0x7F) or 0x80); v = v ushr 7 }
            write(v)
        }

        /** A whole-number field: its tag (wire type 0), then the value. */
        private fun ByteArrayOutputStream.field(number: Int, value: Int) {
            varint(number shl 3)
            varint(value)
        }
    }
}
