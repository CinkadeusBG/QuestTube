package com.questtube.youtube.watch

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.feeds.FeedPage
import com.questtube.youtube.feeds.TvFeedParser
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.innertube.JsonTree
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** What the left panel shows about a video (PLY-7, PLY-8). Display strings are YouTube's English ones. */
data class VideoDetails(
    val id: String,
    val title: String,
    val channel: String?,
    /** `UC…`, opens the channel page. */
    val channelId: String?,
    val channelThumbnailUrl: String?,
    val subscribers: String?,
    /** Whether the signed-in account is subscribed. Null if the response does not say. */
    val subscribed: Boolean?,
    /** "1,847,629,206 views" */
    val views: String?,
    /** "Published on Oct 25, 2009" */
    val published: String?,
    /** "19M" */
    val likes: String?,
    val description: String?,
    /** "2.4M" */
    val commentCount: String?,
    /** The signed-in account's rating of the video. Null if the response does not say. */
    val rating: Rating? = null,
)

/** A video's rating by the signed-in account, as the TV like button reports it (`likeStatus`). */
enum class Rating { LIKE, DISLIKE, INDIFFERENT }

data class Comment(
    val id: String,
    val author: String?,
    val text: String,
    val published: String?,
    val likes: String?,
    val replyCount: Int,
)

data class CommentPage(val comments: List<Comment>, val continuation: String?)

/** Comments are either available from [firstPage], or turned off with YouTube's [message]. */
sealed interface CommentsState {
    data class Available(val firstPage: String) : CommentsState
    data class Off(val message: String?) : CommentsState
}

/** Everything one `next` call returns about a video. Comments need a second call. */
data class WatchPage(
    val details: VideoDetails,
    val related: FeedPage,
    val comments: CommentsState,
)

/** Video details, related videos and comments (PLY-6, PLY-7). Each call is one request. */
interface YouTubeWatch {
    suspend fun watch(videoId: String): WatchPage
    suspend fun moreRelated(continuation: String): FeedPage
    suspend fun comments(continuation: String): CommentPage
}

/** [YouTubeWatch] on the signed-in TV profile, so related videos are personalised. */
class TvYouTubeWatch(private val innerTube: InnerTube) : YouTubeWatch {
    override suspend fun watch(videoId: String): WatchPage =
        TvWatchParser.watch(nextRaw(videoId = videoId)) ?: throw WatchException("no details for video $videoId")

    override suspend fun moreRelated(continuation: String): FeedPage = TvFeedParser.parse(nextRaw(continuation = continuation))

    override suspend fun comments(continuation: String): CommentPage = TvWatchParser.comments(nextRaw(continuation = continuation))

    private suspend fun nextRaw(videoId: String? = null, continuation: String? = null): JsonObject = withContext(Dispatchers.IO) {
        innerTube.call(ClientProfiles.TV, "next", buildJsonObject {
            if (videoId != null) put("videoId", videoId)
            if (continuation != null) put("continuation", continuation)
        }).json
    }
}

class WatchException(message: String) : Exception(message)

/**
 * Reads TV-profile `next` responses. Shapes seen 17 Dec 2026, no reference source (YouTube.js has
 * no TV client any more):
 * - details: `singleColumnWatchNextResults.results…videoMetadataRenderer`, with `owner.videoOwnerRenderer`;
 *   likes and description in the `structuredDescriptionContentRenderer` engagement panel.
 * - related: `singleColumnWatchNextResults.pivot.sectionListRenderer`, shelves of `tileRenderer`, paged.
 * - comments: the `comment-item-section` panel carries a `reloadContinuationData` token; `next` with it
 *   returns `itemSectionContinuation` of `commentThreadRenderer`, 20 a page.
 */
object TvWatchParser {
    fun watch(root: JsonObject): WatchPage? {
        val swn = root.obj("contents")?.obj("singleColumnWatchNextResults") ?: return null
        val meta = swn.obj("results")?.let { first(it, "videoMetadataRenderer") } ?: return null
        val id = meta.str("videoId") ?: return null
        val title = JsonTree.text(meta["title"]) ?: return null
        val owner = meta.obj("owner")?.obj("videoOwnerRenderer")
        val subscribe = owner?.obj("subscribeButton")?.obj("subscribeButtonRenderer")
        val panels = (root["engagementPanels"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.obj("engagementPanelSectionListRenderer") }
        val describe = panels.firstNotNullOfOrNull { first(it, "structuredDescriptionContentRenderer") }
        val header = describe?.let { first(it, "videoDescriptionHeaderRenderer") }
        val likes = header?.let { h ->
            JsonTree.objects(h).mapNotNull { it.obj("factoidRenderer") }
                .firstOrNull { JsonTree.text(it["label"]).equals("Likes", ignoreCase = true) }
                ?.let { JsonTree.text(it["value"]) }
        }
        val body = describe?.let { first(it, "expandableVideoDescriptionBodyRenderer") }
        val commentsPanel = panels.firstOrNull { it.str("panelIdentifier") == "comment-item-section" }

        val details = VideoDetails(
            id = id,
            title = title,
            channel = JsonTree.text(owner?.get("title")),
            channelId = owner?.obj("navigationEndpoint")?.obj("browseEndpoint")?.str("browseId") ?: subscribe?.str("channelId"),
            channelThumbnailUrl = (owner?.obj("thumbnail")?.get("thumbnails") as? JsonArray)?.lastOrNull()?.let { (it as? JsonObject)?.str("url") },
            subscribers = JsonTree.text(owner?.get("subscriberCountText")),
            subscribed = (subscribe?.get("subscribed") as? JsonPrimitive)?.content?.toBooleanStrictOrNull(),
            views = JsonTree.text(meta.obj("viewCount")?.obj("videoViewCountRenderer")?.get("viewCount")),
            published = JsonTree.text(meta["publishedTimeText"]) ?: JsonTree.text(meta["dateText"]),
            likes = likes,
            description = JsonTree.text(body?.get("descriptionBodyText"))?.takeIf { it.isNotBlank() },
            commentCount = commentsPanel?.obj("header")?.obj("engagementPanelTitleHeaderRenderer")?.get("contextualInfo")?.let(JsonTree::text),
            // The TV player's own like button, under `transportControls`.
            rating = root["transportControls"]?.let { first(it, "likeButtonRenderer") }?.str("likeStatus")
                ?.let { s -> Rating.entries.firstOrNull { it.name == s } },
        )
        val pivot = swn.obj("pivot") ?: JsonObject(emptyMap())
        return WatchPage(details, TvFeedParser.parse(pivot), commentsState(commentsPanel))
    }

    /** A comments panel with a token means comments are on. Without one, they are off. */
    private fun commentsState(panel: JsonObject?): CommentsState {
        val token = panel?.let { p ->
            JsonTree.objects(p).mapNotNull { it["continuations"] as? JsonArray }.flatten()
                .firstNotNullOfOrNull { c ->
                    val data = (c as? JsonObject)?.let { it.obj("reloadContinuationData") ?: it.obj("nextContinuationData") }
                    data?.str("continuation")
                }
        }
        if (token != null) return CommentsState.Available(token)
        val message = panel?.let { p ->
            JsonTree.objects(p).firstNotNullOfOrNull { o -> o.obj("messageRenderer")?.let { JsonTree.text(it["text"]) } }
        }
        return CommentsState.Off(message)
    }

    fun comments(root: JsonObject): CommentPage {
        val section = root.obj("continuationContents")?.obj("itemSectionContinuation")
            ?: return CommentPage(emptyList(), null)
        val comments = (section["contents"] as? JsonArray).orEmpty().mapNotNull { item ->
            val c = (item as? JsonObject)?.obj("commentThreadRenderer")?.obj("comment")?.obj("commentRenderer") ?: return@mapNotNull null
            val id = c.str("commentId") ?: return@mapNotNull null
            val text = JsonTree.text(c["contentText"]) ?: return@mapNotNull null
            Comment(
                id = id,
                author = JsonTree.text(c["authorText"]),
                text = text,
                published = JsonTree.text(c["publishedTimeText"]),
                likes = JsonTree.text(c["voteCount"]),
                replyCount = (c["replyCount"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0,
            )
        }
        val next = (section["continuations"] as? JsonArray)?.firstNotNullOfOrNull { (it as? JsonObject)?.obj("nextContinuationData")?.str("continuation") }
        return CommentPage(comments, next)
    }

    private fun first(root: JsonElement, key: String): JsonObject? = JsonTree.objects(root).firstNotNullOfOrNull { it.obj(key) }
    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content
}
