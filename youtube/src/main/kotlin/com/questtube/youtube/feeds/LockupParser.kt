package com.questtube.youtube.feeds

import com.questtube.youtube.innertube.JsonTree
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads a `lockupViewModel`, the item format of TV search results (seen 17 Dec 2026):
 * `contentType` (VIDEO, MUSIC, CHANNEL, PLAYLIST, SHORT), `contentId`, a title in
 * `metadata.lockupMetadataViewModel.title.content`, and rows of text parts beneath it.
 * Shorts, films (`MOVIE`), anything to buy or rent ([PaidContent]) and unknown types are left out.
 */
object LockupParser {
    fun lockup(l: JsonObject): FeedItem? {
        val type = l.str("contentType") ?: return null
        val id = l.str("contentId") ?: return null
        if (PaidContent.isPaid(l)) return null // films to buy or rent: never shown
        val meta = l.obj("metadata")?.obj("lockupMetadataViewModel")
        val title = meta?.obj("title")?.str("content")?.takeIf { it.isNotBlank() } ?: return null
        val rows = (meta.obj("metadata")?.obj("contentMetadataViewModel")?.get("metadataRows") as? JsonArray).orEmpty().map { row ->
            ((row as? JsonObject)?.get("metadataParts") as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonObject)?.obj("text")?.str("content")?.trim()?.takeIf(String::isNotEmpty) }
        }.filter { it.isNotEmpty() }
        val texts = rows.flatten()
        // Metadata-row badges: "4K", "CC", "VR180", "360°" (seen 18 Dec 2026).
        val rowBadges = meta.obj("metadata")?.let { m ->
            JsonTree.objects(m).mapNotNull { it.obj("badgeViewModel")?.str("badgeText") }.toList()
        }.orEmpty()
        val image = l.obj("contentImage")
        val thumb = image?.let(::bestSource)
        val badges = image?.let { img ->
            JsonTree.objects(img).mapNotNull { it.obj("thumbnailBadgeViewModel") }.toList()
        }.orEmpty()

        return when (type) {
            "LOCKUP_CONTENT_TYPE_VIDEO", "LOCKUP_CONTENT_TYPE_MUSIC" -> {
                val live = badges.any { it.str("badgeStyle")?.contains("LIVE") == true || it.str("text") == "LIVE" } ||
                    texts.any { it.endsWith("watching") }
                VideoItem(
                    id = id,
                    title = title,
                    channel = rows.firstOrNull()?.firstOrNull(),
                    duration = if (live) null else badges.firstNotNullOfOrNull { it.str("text") },
                    views = texts.firstOrNull { it.contains(" view") || it.endsWith("watching") },
                    published = texts.firstOrNull { it.endsWith(" ago") || it.startsWith("Streamed") || it.startsWith("Premiere") },
                    thumbnailUrl = thumb,
                    isLive = live,
                    immersive = com.questtube.youtube.streams.VideoProjection.fromBadges(rowBadges),
                    watchedPercent = WatchedPercent.of(image),
                    resumeSeconds = WatchedPercent.resumeSeconds(
                        l.obj("rendererContext")?.obj("commandContext")?.obj("onTap")?.obj("innertubeCommand")?.obj("watchEndpoint")),
                )
            }
            "LOCKUP_CONTENT_TYPE_PLAYLIST" -> PlaylistItem(
                id = id,
                title = title,
                subtitle = rows.firstOrNull()?.firstOrNull(),
                videoCount = badges.firstNotNullOfOrNull { b -> b.str("text")?.takeIf { it.any(Char::isDigit) } },
                thumbnailUrl = thumb,
            )
            "LOCKUP_CONTENT_TYPE_CHANNEL" -> ChannelItem(id, title, texts.joinToString(" • ").ifEmpty { null }, thumb)
            else -> null
        }
    }

    /** Widest `image.sources[]` anywhere under the content image. */
    private fun bestSource(image: JsonObject): String? =
        JsonTree.objects(image).flatMap { o -> ((o["sources"] as? JsonArray).orEmpty()).asSequence().mapNotNull { it as? JsonObject } }
            .maxByOrNull { (it["width"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0 }
            ?.str("url")

    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content
}
