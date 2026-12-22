package com.questtube.lan

import com.questtube.dlna.BrowsePage
import com.questtube.dlna.DlnaItem
import com.questtube.dlna.MediaServer
import com.questtube.state.LanVideo
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.VideoItem

/**
 * A media server's entries as the grid's tiles. The grid, its pager, Up next and the watched marks all work
 * on the feed's tile types, so a folder is drawn as a playlist tile and a file as a video tile. Their ids
 * are LAN keys ([com.questtube.state.LanKeys]), which no YouTube request accepts. Pure, so tested on the PC.
 */
object LanTiles {
    /** A folder's tile. [count] is how many entries it holds, null when that is not known. */
    fun folder(key: String, folder: DlnaItem.Folder, count: Int? = stated(folder)) = PlaylistItem(
        id = key,
        title = folder.title,
        subtitle = null,
        videoCount = badge(count),
        thumbnailUrl = folder.thumbnailUrl,
    )

    /**
     * The count a folder states for itself, when it can be believed. A stated 0 cannot: Jellyfin writes 0 for
     * folders it has not counted (its Genres held 18 and 25, 21 Dec 2026), so 0 is "not known" until asked.
     */
    fun stated(folder: DlnaItem.Folder): Int? = folder.childCount?.takeIf { it > 0 }

    /** What a folder tile says in its corner. */
    fun badge(count: Int?): String = when (count) {
        null -> "Folder"
        0 -> "Empty"
        1 -> "1 item"
        else -> "$count items"
    }

    /**
     * How many files a folder holds for playing, for Up next's "3 of 547" while only some pages are loaded:
     * the server's [total] less the entries seen so far that are not playable files ([others]: subfolders,
     * music, photos). Null when the server gave no total. It settles as pages load.
     */
    fun videoTotal(total: Int?, others: Int): Int? = total?.takeIf { it > 0 }?.let { (it - others).coerceAtLeast(0) }

    /** The file to play for [item], or null when the server offers no way to fetch it as video. */
    fun video(key: String, server: MediaServer, item: DlnaItem.Video, folderTitle: String?): LanVideo? {
        val r = item.primary ?: return null
        return LanVideo(
            key = key,
            serverId = server.udn,
            objectId = item.id,
            title = item.title,
            url = r.url,
            mime = r.mime,
            sizeBytes = r.sizeBytes,
            durationMs = r.durationMs,
            width = r.width,
            height = r.height,
            folder = folderTitle,
            server = server.name,
        )
    }

    /** The tile: the kind of file and its picture size where the channel goes, its size on the last line. */
    fun tile(video: LanVideo, thumbnailUrl: String?) = VideoItem(
        id = video.key,
        title = video.title,
        channel = listOfNotNull(container(video.mime), resolution(video.width, video.height)).joinToString(" · ").ifEmpty { null },
        duration = video.durationMs?.let(::length),
        views = video.sizeBytes?.let(::size),
        published = null,
        thumbnailUrl = thumbnailUrl,
    )

    /**
     * Where the next page starts, or null after the last: when the server says how many there are, by that;
     * when it does not, a page shorter than asked for is the last.
     */
    fun next(start: Int, page: BrowsePage, asked: Int): Int? {
        if (page.returned <= 0) return null
        val next = start + page.returned
        val total = page.total?.takeIf { it > 0 }
        return if (total != null) next.takeIf { it < total } else next.takeIf { page.returned >= asked }
    }

    /** "Jellyfin · 192.168.1.10": what tells two servers apart under their names. */
    fun detail(server: MediaServer): String? =
        listOfNotNull(server.model ?: server.manufacturer, host(server.location)).joinToString(" · ").ifEmpty { null }

    fun host(location: String): String? = Regex("^https?://\\[?([^/\\]:]+)").find(location)?.groupValues?.get(1)

    /** "MKV", "MP4": the kind of file, from the MIME type the server gives. */
    fun container(mime: String?): String? = when (mime?.substringBefore(';')?.trim()?.lowercase()) {
        null, "" -> null
        "video/x-matroska", "video/x-mkv" -> "MKV"
        "video/mp4", "video/x-m4v" -> "MP4"
        "video/webm" -> "WebM"
        "video/quicktime" -> "MOV"
        "video/x-msvideo", "video/avi" -> "AVI"
        "video/mp2t", "video/vnd.dlna.mpeg-tts" -> "TS"
        "video/mpeg" -> "MPEG"
        "video/x-ms-wmv" -> "WMV"
        "video/x-flv" -> "FLV"
        else -> mime.substringAfter('/').substringBefore(';').removePrefix("x-").uppercase().take(8)
    }

    fun resolution(width: Int?, height: Int?): String? =
        if (width != null && height != null && width > 0 && height > 0) "$width×$height" else null

    /** "1:02:03", "8:29". */
    fun length(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }

    /** "1.64 GB", "53 MB". */
    fun size(bytes: Long): String = when {
        bytes >= 1L shl 30 -> "%.2f GB".format(java.util.Locale.US, bytes / 1073741824.0)
        bytes >= 1L shl 20 -> "%d MB".format(bytes / 1048576)
        else -> "%d KB".format(maxOf(1, bytes / 1024))
    }
}
