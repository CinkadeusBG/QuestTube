package com.questtube.youtube.feeds

import com.questtube.youtube.innertube.JsonTree
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads a TV-profile `browse` response (first page or continuation) into a [FeedPage].
 *
 * Shapes seen in captured responses, 17 Dec 2026:
 * - Home: `tvBrowseRenderer > tvSurfaceContentRenderer > sectionListRenderer > shelfRenderer >
 *   horizontalListRenderer > tileRenderer`. Shelves are flattened into one list.
 * - Subscriptions: a `tvSecondaryNavRenderer` with one tab per channel and "All" first. Only the
 *   selected tab is read.
 * - History, Playlists: `gridRenderer > tileRenderer`.
 * - A playlist (`VL…`): `twoColumnRenderer`, header in `leftColumn`, `playlistVideoListRenderer` on the right.
 *
 * Items are `tileRenderer`s; search results are `lockupViewModel`s ([LockupParser]). Ads (no `contentType`, or an ad badge) and Shorts are left out.
 * Fields are read tolerantly; a tile that lacks an ID or title is skipped, never fatal (architecture §4.4).
 */
object TvFeedParser {
    /** Subtrees that never hold feed items. */
    private val SKIP = setOf(
        "responseContext", "frameworkUpdates", "onResponseReceivedActions", "adSlotRenderer",
        "tvMastheadRenderer", "pageTopAdLayoutRenderer", "leftColumn", "onLongPressCommand", "menu",
    )

    /** Containers whose own `continuations` page the whole list (not one shelf). */
    private val PAGED_CONTAINERS = setOf(
        "sectionListRenderer", "gridRenderer", "playlistVideoListRenderer",
        "sectionListContinuation", "gridContinuation", "playlistVideoListContinuation",
        // A shelf's own continuation (channel uploads, search results). Only ever at the top of a response.
        "horizontalListContinuation",
    )

    fun parse(root: JsonObject): FeedPage {
        val scope = selectedTab(root) ?: root
        val seen = HashSet<String>()
        val items = tiles(scope).mapNotNull(::item).filter { seen.add(it.id) }.toList()
        return FeedPage(items, continuation(scope) ?: continuation(root), title(root))
    }

    /** Subscriptions lists one tab per channel. Read the selected one, else the first. */
    private fun selectedTab(root: JsonObject): JsonObject? {
        val nav = JsonTree.objects(root).firstNotNullOfOrNull { it["tvSecondaryNavRenderer"] as? JsonObject } ?: return null
        val tabs = JsonTree.objects(nav).mapNotNull { it["tabRenderer"] as? JsonObject }.toList()
        return tabs.firstOrNull { (it["selected"] as? JsonPrimitive)?.content == "true" } ?: tabs.firstOrNull()
    }

    /** A `tileRenderer` or `lockupViewModel` wrapper to its item. */
    fun item(wrapper: JsonObject): FeedItem? =
        (wrapper["tileRenderer"] as? JsonObject)?.let(::tile)
            ?: (wrapper["lockupViewModel"] as? JsonObject)?.let(LockupParser::lockup)

    /** Item wrappers (objects holding a `tileRenderer` or `lockupViewModel`) in document order. */
    fun tiles(root: JsonElement): Sequence<JsonObject> = sequence {
        val stack = ArrayDeque<JsonElement>().apply { add(root) }
        while (stack.isNotEmpty()) {
            when (val e = stack.removeLast()) {
                is JsonObject -> {
                    if (e["tileRenderer"] is JsonObject || e["lockupViewModel"] is JsonObject) yield(e)
                    else e.entries.reversed().forEach { (k, v) -> if (k !in SKIP) stack.addLast(v) }
                }
                is JsonArray -> e.reversed().forEach(stack::addLast)
                else -> {}
            }
        }
    }

    /** A list container's own `nextContinuationData` token. */
    fun token(container: JsonObject): String? =
        (container["continuations"] as? JsonArray)?.firstNotNullOfOrNull { c ->
            val data = (c as? JsonObject)?.let { it["nextContinuationData"] ?: it["reloadContinuationData"] } as? JsonObject
            (data?.get("continuation") as? JsonPrimitive)?.content
        }

    /** The outermost paged container's `nextContinuationData`, found before any shelf's own. */
    fun continuation(root: JsonElement): String? {
        val stack = ArrayDeque<JsonElement>().apply { add(root) }
        while (stack.isNotEmpty()) {
            when (val e = stack.removeFirst()) { // breadth first: outer containers before inner ones
                is JsonObject -> for ((k, v) in e) {
                    if (k in SKIP) continue
                    if (k in PAGED_CONTAINERS && v is JsonObject) {
                        token(v)?.let { return it }
                    }
                    stack.addLast(v)
                }
                is JsonArray -> e.forEach(stack::addLast)
                else -> {}
            }
        }
        return null
    }

    private fun title(root: JsonObject): String? = JsonTree.objects(root).firstNotNullOfOrNull { o ->
        listOf("tvSurfaceHeaderRenderer", "entityMetadataRenderer", "tvSecondaryNavRenderer")
            .firstNotNullOfOrNull { (o[it] as? JsonObject)?.get("title") }
            ?.let(JsonTree::text)
    }

    /** One tile to an item, or null for ads, Shorts, films to buy or rent, and anything unrecognised. */
    fun tile(t: JsonObject): FeedItem? {
        val type = (t["contentType"] as? JsonPrimitive)?.content ?: return null // ads carry none
        if (JsonTree.objects(t).any { it.containsKey("adBadgeViewModel") }) return null
        if (PaidContent.isPaid(t)) return null // films to buy or rent: never shown
        val meta = t.obj("metadata")?.obj("tileMetadataRenderer")
        val title = JsonTree.text(meta?.get("title"))?.takeIf { it.isNotBlank() } ?: return null
        val header = t.obj("header")?.obj("tileHeaderRenderer")
        val thumb = bestThumbnail(header?.obj("thumbnail"))
        val lines = lineTexts(meta)
        val overlay = header?.let(::timeOverlay)
        val select = t.obj("onSelectCommand")

        // A podcast show is a VIDEO tile whose selection opens a playlist page (seen on home, 17 Dec 2026).
        val opensPlaylist = select?.obj("watchEndpoint") == null &&
            select?.obj("browseEndpoint")?.str("browseId")?.startsWith("VL") == true
        val kind = if (type == "TILE_CONTENT_TYPE_VIDEO" && opensPlaylist) "TILE_CONTENT_TYPE_PLAYLIST" else type

        return when (kind) {
            "TILE_CONTENT_TYPE_VIDEO" -> {
                val watch = select?.obj("watchEndpoint")
                val id = watch?.str("videoId") ?: t.str("contentId") ?: return null
                val texts = lines.flatten()
                val badges = badgeLabels(meta)
                val live = overlay?.second == "LIVE" || badges.any { it.equals("LIVE", true) } ||
                    texts.any { it.endsWith("watching") }
                VideoItem(
                    id = id,
                    title = title,
                    channel = lines.firstOrNull()?.firstOrNull(),
                    duration = if (live) null else overlay?.first,
                    views = texts.firstOrNull { it.contains(" view") || it.endsWith("watching") },
                    published = texts.firstOrNull { it.endsWith(" ago") || it.startsWith("Streamed") || it.startsWith("Premiere") },
                    thumbnailUrl = thumb,
                    isLive = live,
                    playlistId = watch?.str("playlistId"),
                    immersive = com.questtube.youtube.streams.VideoProjection.fromBadges(badges),
                    feedback = FeedbackMenu.fromTile(t),
                    watchedPercent = WatchedPercent.of(header),
                    resumeSeconds = WatchedPercent.resumeSeconds(watch),
                )
            }
            "TILE_CONTENT_TYPE_PLAYLIST" -> {
                val browseId = select?.obj("browseEndpoint")?.str("browseId")
                val id = browseId?.removePrefix("VL") ?: select?.obj("watchEndpoint")?.str("playlistId") ?: return null
                PlaylistItem(id, title, lines.firstOrNull()?.firstOrNull(), overlay?.first, thumb)
            }
            "TILE_CONTENT_TYPE_CHANNEL" -> {
                val id = select?.obj("browseEndpoint")?.str("browseId") ?: t.str("contentId") ?: return null
                ChannelItem(id, title, lines.flatten().firstOrNull(), thumb)
            }
            else -> null // TILE_CONTENT_TYPE_SHORTS and anything new
        }
    }

    /** Each `lineRenderer` as its item texts, without the "•" separators. */
    private fun lineTexts(meta: JsonObject?): List<List<String>> =
        (meta?.get("lines") as? JsonArray).orEmpty().mapNotNull { line ->
            val items = (line as? JsonObject)?.obj("lineRenderer")?.get("items") as? JsonArray ?: return@mapNotNull null
            items.mapNotNull { (it as? JsonObject)?.obj("lineItemRenderer")?.get("text")?.let(JsonTree::text)?.trim() }
                .filter { it.isNotEmpty() && it != "•" }
        }.filter { it.isNotEmpty() }

    private fun badgeLabels(meta: JsonObject?): List<String> =
        if (meta == null) emptyList()
        else JsonTree.objects(meta).mapNotNull { it.obj("metadataBadgeRenderer")?.str("label") }.toList()

    /** Text and style of the time overlay: ("8:29", "DEFAULT"), ("LIVE", "LIVE"), ("3 videos", …). */
    private fun timeOverlay(header: JsonObject): Pair<String?, String?>? =
        (header["thumbnailOverlays"] as? JsonArray)?.firstNotNullOfOrNull { (it as? JsonObject)?.obj("thumbnailOverlayTimeStatusRenderer") }
            ?.let { JsonTree.text(it["text"]) to it.str("style") }

    private fun bestThumbnail(thumbnail: JsonObject?): String? =
        (thumbnail?.get("thumbnails") as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.maxByOrNull { (it["width"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0 }
            ?.str("url")
            ?.let { if (it.startsWith("//")) "https:$it" else it }

    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content
}
