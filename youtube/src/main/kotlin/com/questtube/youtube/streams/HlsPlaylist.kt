package com.questtube.youtube.streams

import java.net.URI

/** One `#EXT-X-STREAM-INF` entry of an HLS master playlist. */
data class HlsVariant(
    val uri: String,
    val bandwidth: Long?,
    val width: Int?,
    val height: Int?,
    val fps: Double?,
    val codecs: String?,
)

/** An HLS media playlist: its segments and whether the stream is still running. */
data class HlsMediaPlaylist(
    val targetDurationSeconds: Int?,
    val mediaSequence: Long?,
    val segmentUris: List<String>,
    val ended: Boolean,
)

/**
 * Just enough HLS reading for the test bench and for choosing a live variant. Playback itself goes
 * through Media3's HLS source, which reads the playlists again on its own.
 */
object HlsPlaylistParser {
    private val ATTR = Regex("""([A-Z0-9-]+)=("[^"]*"|[^,]*)""")

    fun isMaster(text: String): Boolean = text.lineSequence().any { it.startsWith("#EXT-X-STREAM-INF") }

    fun master(text: String, baseUrl: String): List<HlsVariant> {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val out = mutableListOf<HlsVariant>()
        for ((i, line) in lines.withIndex()) {
            if (!line.startsWith("#EXT-X-STREAM-INF:")) continue
            val uri = lines.getOrNull(i + 1)?.takeIf { !it.startsWith("#") } ?: continue
            val attrs = attributes(line.substringAfter(':'))
            val res = attrs["RESOLUTION"]?.split('x')
            out += HlsVariant(
                uri = resolve(baseUrl, uri),
                bandwidth = attrs["BANDWIDTH"]?.toLongOrNull(),
                width = res?.getOrNull(0)?.toIntOrNull(),
                height = res?.getOrNull(1)?.toIntOrNull(),
                fps = attrs["FRAME-RATE"]?.toDoubleOrNull(),
                codecs = attrs["CODECS"],
            )
        }
        return out
    }

    fun media(text: String, baseUrl: String): HlsMediaPlaylist {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        return HlsMediaPlaylist(
            targetDurationSeconds = lines.firstOrNull { it.startsWith("#EXT-X-TARGETDURATION:") }
                ?.substringAfter(':')?.toIntOrNull(),
            mediaSequence = lines.firstOrNull { it.startsWith("#EXT-X-MEDIA-SEQUENCE:") }
                ?.substringAfter(':')?.toLongOrNull(),
            segmentUris = lines.filter { !it.startsWith("#") }.map { resolve(baseUrl, it) },
            ended = lines.any { it == "#EXT-X-ENDLIST" },
        )
    }

    private fun attributes(list: String): Map<String, String> =
        ATTR.findAll(list).associate { it.groupValues[1] to it.groupValues[2].removeSurrounding("\"") }

    private fun resolve(base: String, ref: String): String =
        if (ref.startsWith("http://") || ref.startsWith("https://")) ref else URI(base).resolve(ref).toString()
}
