package com.questtube.youtube.feeds

import com.questtube.youtube.innertube.JsonTree
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** One titled row on a channel page. [continuation] pages the row itself (TV has no "see all" page). */
data class ChannelShelf(val title: String?, val items: List<FeedItem>, val continuation: String?)

/** A channel page (BRW-3): header, then shelves. [uploads] is the "Videos" shelf when the channel has one. */
data class ChannelPage(
    val id: String,
    val title: String?,
    val handle: String?,
    val subscribers: String?,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val subscribed: Boolean?,
    val description: String?,
    val shelves: List<ChannelShelf>,
    val uploads: ChannelShelf?,
)

/**
 * TV channel `browse` (seen 17 Dec 2026): `tvSurfaceContentRenderer.header.channelHeaderRenderer`
 * and a `sectionListRenderer` of titled shelves. Browsing a shelf's own endpoint (`browseId` with
 * `params`) returns the same page again on TV, so a shelf is paged with its own continuation instead.
 */
object TvChannelParser {
    fun parse(channelId: String, root: JsonObject): ChannelPage {
        val surface = JsonTree.objects(root).firstNotNullOfOrNull { it["tvSurfaceContentRenderer"] as? JsonObject }
        val header = (surface?.get("header") as? JsonObject)?.get("channelHeaderRenderer") as? JsonObject
        val subtitle = ((header?.get("subtitle") as? JsonObject)?.get("lineRenderer") as? JsonObject)?.get("items") as? JsonArray
        val subtitleTexts = subtitle.orEmpty().mapNotNull { (it as? JsonObject)?.get("lineItemRenderer")?.let { li -> JsonTree.text((li as JsonObject)["text"]) } }
            .filter { it.isNotBlank() && it != "•" }
        val subscribe = header?.let { h -> JsonTree.objects(h).firstNotNullOfOrNull { it["subscribeButtonRenderer"] as? JsonObject } }

        val shelves = mutableListOf<ChannelShelf>()
        var uploads: ChannelShelf? = null
        val section = (surface?.get("content") as? JsonObject)?.get("sectionListRenderer") as? JsonObject
        for (entry in (section?.get("contents") as? JsonArray).orEmpty()) {
            val shelf = (entry as? JsonObject)?.get("shelfRenderer") as? JsonObject ?: continue
            val list = (shelf["content"] as? JsonObject)?.get("horizontalListRenderer") as? JsonObject ?: continue
            val title = JsonTree.objects(shelf["headerRenderer"] ?: JsonObject(emptyMap()))
                .firstNotNullOfOrNull { it["avatarLockupRenderer"] as? JsonObject }?.let { JsonTree.text(it["title"]) }
            val seen = HashSet<String>()
            val items = TvFeedParser.tiles(list).mapNotNull(TvFeedParser::item).filter { seen.add(it.id) }.toList()
            if (items.isEmpty()) continue // Shorts, posts, anything we do not show
            val row = ChannelShelf(title, items, TvFeedParser.token(list))
            shelves += row
            if (uploads == null && isUploads(shelf, title)) uploads = row
        }
        return ChannelPage(
            id = channelId,
            title = JsonTree.text(header?.get("title")),
            handle = subtitleTexts.firstOrNull { it.startsWith("@") },
            subscribers = subtitleTexts.firstOrNull { it.contains("subscriber") },
            avatarUrl = widest(header?.get("avatar")),
            bannerUrl = widest(header?.get("backgroundImage")),
            subscribed = (subscribe?.get("subscribed") as? JsonPrimitive)?.content?.toBooleanStrictOrNull(),
            description = header?.let { h ->
                JsonTree.objects(h).firstNotNullOfOrNull { it["selectableTextRenderer"] as? JsonObject }?.let { JsonTree.text(it["compactDescription"]) }
            },
            shelves = shelves,
            uploads = uploads,
        )
    }

    /** The uploads shelf links to the channel's `videos` tab. Its params are protobuf with that word in them. */
    private fun isUploads(shelf: JsonObject, title: String?): Boolean {
        val params = ((shelf["endpoint"] as? JsonObject)?.get("browseEndpoint") as? JsonObject)?.get("params")?.let { (it as? JsonPrimitive)?.content }
        val decoded = params?.let { runCatching { String(java.util.Base64.getUrlDecoder().decode(it.replace("%3D", "=")), Charsets.ISO_8859_1) }.getOrNull() }
        return decoded?.contains("videos") == true || title == "Videos"
    }

    private fun widest(image: kotlinx.serialization.json.JsonElement?): String? =
        ((image as? JsonObject)?.get("thumbnails") as? JsonArray)?.mapNotNull { it as? JsonObject }
            ?.maxByOrNull { (it["width"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0 }
            ?.let { (it["url"] as? JsonPrimitive)?.content }
}

/**
 * TV `search` (seen 17 Dec 2026): a `sectionListRenderer` whose first shelf is the results, with its
 * own continuation, followed by "Previously watched", "People also search for", and Shorts shelves.
 * Only the results shelf is read, so paging stays coherent. A continuation response is a
 * `horizontalListContinuation`, read by [TvFeedParser].
 */
object TvSearchParser {
    fun parse(root: JsonObject): FeedPage {
        if (root["continuationContents"] != null) return TvFeedParser.parse(root)
        val section = JsonTree.objects(root).firstNotNullOfOrNull { it["sectionListRenderer"] as? JsonObject }
            ?: return FeedPage(emptyList(), null)
        val results = (section["contents"] as? JsonArray).orEmpty()
            .firstNotNullOfOrNull { ((it as? JsonObject)?.get("shelfRenderer") as? JsonObject)?.get("content")?.let { c -> (c as JsonObject)["horizontalListRenderer"] as? JsonObject } }
            ?: return FeedPage(emptyList(), null)
        val seen = HashSet<String>()
        val items = TvFeedParser.tiles(results).mapNotNull(TvFeedParser::item).filter { seen.add(it.id) }.toList()
        return FeedPage(items, TvFeedParser.token(results))
    }
}

/**
 * Google's suggest service answers `window.google.ac.h([query, [[suggestion, 0, [...]], ...], {...}])`.
 * Request shape per YouTube.js `Innertube.getSearchSuggestions`, read 17 Dec 2026.
 */
object SuggestionsParser {
    fun parse(text: String): List<String> = runCatching {
        val body = text.substringAfter("(").substringBeforeLast(")")
        Json.parseToJsonElement(body).jsonArray[1].jsonArray.mapNotNull { (it as? JsonArray)?.firstOrNull()?.jsonPrimitive?.content }
    }.getOrDefault(emptyList())
}
