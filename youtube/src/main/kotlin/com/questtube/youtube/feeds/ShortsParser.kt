package com.questtube.youtube.feeds

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The Shorts sequence (issue #25), as YouTube's own Shorts player walks it. Read from YouTube.js
 * (`getShortsVideoInfo`, `ShortFormVideoInfo`) and SmartTube (`BrowseApiHelper`, `ReelContinuationResult`),
 * 19 Dec 2026, and checked on the signed-in TV client the same day:
 * - `reel/reel_item_watch` with a seedless start answers with the first Short in
 *   `replacementEndpoint.reelWatchEndpoint` and the sequence token in `sequenceContinuation`.
 * - `reel/reel_watch_sequence` with `{sequenceParams: token}` answers with Shorts in
 *   `entries[].command.reelWatchEndpoint` and the next token in `continuation` (or, in YouTube.js's
 *   reading, `continuationEndpoint.continuationCommand.token`).
 * The entries carry a video ID and a tall thumbnail, but no title or channel: those come with each Short's
 * details when it plays.
 */
object ShortsParser {
    /** The start: the first Short (or null) and the token for the sequence after it. */
    data class Start(val first: VideoItem?, val sequence: String?)

    fun start(root: JsonObject): Start = Start(
        first = (root.obj("replacementEndpoint")?.obj("reelWatchEndpoint"))?.let(::short),
        sequence = root.str("sequenceContinuation") ?: continuationOf(root),
    )

    fun sequence(root: JsonObject): FeedPage = FeedPage(
        items = (root["entries"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonObject)?.obj("command")?.obj("reelWatchEndpoint")?.let(::short) },
        continuation = root.str("continuation") ?: continuationOf(root),
    )

    private fun continuationOf(root: JsonObject): String? =
        root.obj("continuationEndpoint")?.obj("continuationCommand")?.str("token")

    private fun short(e: JsonObject): VideoItem? {
        val id = e.str("videoId")?.takeIf { it.isNotBlank() } ?: return null
        val thumb = ((e.obj("thumbnail")?.get("thumbnails") as? JsonArray)?.lastOrNull() as? JsonObject)?.str("url")
        return VideoItem(id = id, title = "", channel = null, duration = null, views = null, published = null,
            thumbnailUrl = thumb ?: "https://i.ytimg.com/vi/$id/frame0.jpg")
    }

    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content
}
