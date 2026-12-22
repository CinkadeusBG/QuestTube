package com.questtube.dlna

/** One entry in a server's listing. Titles are the server's own strings. */
sealed interface DlnaItem {
    val id: String
    val parentId: String?
    val title: String
    val thumbnailUrl: String?

    /** A container: a library, a folder, a series, a season. */
    data class Folder(
        override val id: String,
        override val parentId: String?,
        override val title: String,
        /** How many entries it says it holds; null when it does not say. */
        val childCount: Int?,
        override val thumbnailUrl: String?,
    ) : DlnaItem

    /** A video file. [resources] are the ways the server offers to send it, in its own order. */
    data class Video(
        override val id: String,
        override val parentId: String?,
        override val title: String,
        val resources: List<Resource>,
        override val thumbnailUrl: String?,
        /** `dc:date` as the server wrote it, usually `YYYY-MM-DD…`. */
        val date: String?,
    ) : DlnaItem {
        /**
         * The resource to play: the file as it is when the server offers that, before anything it
         * transcodes, since a transcode costs the server work and usually cannot seek.
         */
        val primary: Resource? get() = resources.firstOrNull { it.isVideo && !it.transcoded } ?: resources.firstOrNull { it.isVideo }
    }
}

/** One way to fetch a file: a plain HTTP address and what the server says about what is behind it. */
data class Resource(
    val url: String,
    /** The MIME type from `protocolInfo`, lower case; null when it names none. */
    val mime: String?,
    val durationMs: Long?,
    val sizeBytes: Long?,
    val width: Int?,
    val height: Int?,
    /** Bytes a second, as UPnP counts it; null when not given. */
    val bitrate: Long?,
    /** The server converts the file as it sends it (`DLNA.ORG_CI=1`). */
    val transcoded: Boolean,
    /** Whether the server says a byte range can be asked for (`DLNA.ORG_OP`), which seeking needs. Null: it does not say. */
    val byteSeek: Boolean?,
    /** The whole `protocolInfo`, kept for the bench. */
    val protocolInfo: String?,
) {
    val isVideo: Boolean get() = mime?.startsWith("video/") == true
}

/** One page of a folder's listing. */
data class BrowsePage(
    /** Folders and videos, in the server's order. */
    val items: List<DlnaItem>,
    /** How many entries the server returned in this page, including the ones left out of [items]. */
    val returned: Int,
    /** How many entries the folder holds in all; null when the server does not know. */
    val total: Int?,
    /** Entries that are neither folders nor videos (music, photos), or that could not be read. */
    val skipped: Int,
)

/** Reads DIDL-Lite, the XML a `Browse` answer carries its entries in. */
object Didl {
    /** The folders and videos in [xml], and how many other entries were left out. */
    fun parse(xml: String, log: (String) -> Unit = {}): Pair<List<DlnaItem>, Int> {
        val root = Xml.parseLenient(xml).documentElement ?: return emptyList<DlnaItem>() to 0
        val items = ArrayList<DlnaItem>()
        var skipped = 0
        for (e in root.elements()) {
            val item = try {
                when (e.local) {
                    "container" -> folder(e)
                    "item" -> video(e)
                    else -> null
                }
            } catch (ex: Exception) {
                // One odd entry never fails the page (as the YouTube parsers do).
                log("an entry could not be read: ${ex.javaClass.simpleName}")
                null
            }
            if (item != null) items += item else skipped++
        }
        return items to skipped
    }

    private fun folder(e: org.w3c.dom.Element): DlnaItem.Folder? {
        val id = e.attr("id") ?: return null
        return DlnaItem.Folder(
            id = id,
            parentId = e.attr("parentID"),
            title = e.text("title") ?: return null,
            childCount = e.attr("childCount")?.toIntOrNull(),
            thumbnailUrl = art(e),
        )
    }

    /** An item, when it is a video: by its class, or by what its resources hold. */
    private fun video(e: org.w3c.dom.Element): DlnaItem.Video? {
        val id = e.attr("id") ?: return null
        val title = e.text("title") ?: return null
        val all = e.children("res").mapNotNull(::resource)
        val videoClass = e.text("class")?.startsWith("object.item.videoItem") == true
        // A video item's resources also list its pictures and subtitles; only the video ones play.
        val playable = all.filter { it.isVideo || (videoClass && it.mime == null) }
        if (playable.isEmpty()) return null
        return DlnaItem.Video(id, e.attr("parentID"), title, playable, art(e), e.text("date"))
    }

    private fun art(e: org.w3c.dom.Element): String? =
        (e.text("albumArtURI") ?: e.text("icon"))?.takeIf { it.startsWith("http://") || it.startsWith("https://") }

    private fun resource(e: org.w3c.dom.Element): Resource? {
        val url = e.textContent?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: return null
        val info = e.attr("protocolInfo")
        // protocol:network:contentFormat:additionalInfo
        val parts = info?.split(':', limit = 4).orEmpty()
        val mime = parts.getOrNull(2)?.trim()?.lowercase()?.takeIf { it.contains('/') }
        val flags = parts.getOrNull(3).orEmpty().split(';').mapNotNull {
            val eq = it.indexOf('=')
            if (eq <= 0) null else it.substring(0, eq).trim().uppercase() to it.substring(eq + 1).trim()
        }.toMap()
        val (w, h) = e.attr("resolution")?.lowercase()?.split('x')?.takeIf { it.size == 2 }
            ?.let { it[0].trim().toIntOrNull() to it[1].trim().toIntOrNull() } ?: (null to null)
        return Resource(
            url = url,
            mime = mime,
            durationMs = e.attr("duration")?.let(::durationMs),
            sizeBytes = e.attr("size")?.toLongOrNull(),
            width = w,
            height = h,
            bitrate = e.attr("bitrate")?.toLongOrNull(),
            transcoded = flags["DLNA.ORG_CI"] == "1",
            // Two digits: time seek, then byte seek.
            byteSeek = flags["DLNA.ORG_OP"]?.takeIf { it.length == 2 }?.let { it[1] == '1' },
            protocolInfo = info,
        )
    }

    /** `H+:MM:SS[.F+]` to milliseconds; null for anything else, and for zero, which servers send for "unknown". */
    fun durationMs(text: String): Long? {
        val parts = text.trim().split(':')
        if (parts.size != 3) return null
        val h = parts[0].toLongOrNull() ?: return null
        val m = parts[1].toLongOrNull() ?: return null
        val s = parts[2].toDoubleOrNull() ?: return null
        if (h < 0 || m !in 0..59 || s < 0.0 || s >= 60.0) return null
        return (h * 3_600_000 + m * 60_000 + Math.round(s * 1000)).takeIf { it > 0 }
    }
}
