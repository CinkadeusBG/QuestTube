package com.questtube.youtube.actions

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.auth.AccountInfo
import com.questtube.youtube.innertube.InnerTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** The account writes the app makes: like, subscribe, save to Watch later, and their undos. */
interface YouTubeActions {
    suspend fun like(videoId: String)
    suspend fun dislike(videoId: String)
    /** Clears a like or a dislike. */
    suspend fun removeLike(videoId: String)
    suspend fun subscribe(channelId: String)
    suspend fun unsubscribe(channelId: String)
    suspend fun saveToWatchLater(videoId: String)
    /** Returns false when the video is not on the first page of Watch later, so there was nothing to remove. */
    suspend fun removeFromWatchLater(videoId: String): Boolean
}

class WriteRefusedException(message: String) : Exception(message)

/** Asked before every write. It throws [WriteRefusedException] to stop the write before anything is sent. */
fun interface WriteGuard {
    fun check()

    companion object {
        /** The app on the owner's headset, once the owner's account signs in at the end of Phase 7. */
        val ALLOW_ALL = WriteGuard { }
    }
}

/**
 * The test bench's guard: writes go only to the account named in the bench config. It refuses with no
 * request at all when nothing is signed in or no account is named, and after one read-only
 * `accounts_list` call when the signed-in account is a different one. The answer is kept for the run.
 */
class TestAccountWriteGuard(
    private val namedHandle: String?,
    private val signedIn: () -> Boolean,
    private val account: () -> AccountInfo,
) : WriteGuard {
    private var verified = false

    @Synchronized
    override fun check() {
        if (verified) return
        if (namedHandle.isNullOrBlank()) throw WriteRefusedException("no test account is named in the bench config")
        if (!signedIn()) throw WriteRefusedException("not signed in")
        val handle = account().handle
        if (handle == null || !handle.equals(namedHandle, ignoreCase = true)) {
            throw WriteRefusedException("the signed-in account is not the named test account")
        }
        verified = true
    }
}

/**
 * The writes on the signed-in TV profile. Request bodies follow YouTube.js (`InteractionManager`,
 * `PlaylistManager`, the `LikeEndpoint`/`SubscribeEndpoint`/`PlaylistEditEndpoint` classes, read
 * 17 Dec 2026), and match the endpoints the TV responses themselves carry. Each write is one call and is
 * never retried.
 */
class TvYouTubeActions(
    private val innerTube: InnerTube,
    private val guard: WriteGuard,
) : YouTubeActions {

    override suspend fun like(videoId: String) = write("like/like", likeBody(videoId))

    // YouTube.js `LikeEndpoint` (read 17 Dec 2026): DISLIKE goes to like/dislike, same body as like.
    override suspend fun dislike(videoId: String) = write("like/dislike", likeBody(videoId))

    override suspend fun removeLike(videoId: String) = write("like/removelike", likeBody(videoId))

    override suspend fun subscribe(channelId: String) = write("subscription/subscribe", subscribeBody(channelId, SUBSCRIBE_PARAMS))

    override suspend fun unsubscribe(channelId: String) = write("subscription/unsubscribe", subscribeBody(channelId, UNSUBSCRIBE_PARAMS))

    override suspend fun saveToWatchLater(videoId: String) = write("browse/edit_playlist", buildJsonObject {
        put("playlistId", "WL")
        putJsonArray("actions") { addJsonObject { put("action", "ACTION_ADD_VIDEO"); put("addedVideoId", videoId) } }
    })

    /**
     * Removing takes the playlist entry's own ID, not the video ID. It is read from the "Remove from Watch
     * later" endpoint on the video's tile in the first page of Watch later, as the TV app does.
     */
    override suspend fun removeFromWatchLater(videoId: String): Boolean {
        guard.check()
        val page = withContext(Dispatchers.IO) {
            innerTube.call(ClientProfiles.TV, "browse", buildJsonObject { put("browseId", "VLWL") }).raw
        }
        val endpoint = WatchLaterParser.removeEndpoint(Json.parseToJsonElement(page), videoId) ?: return false
        write("browse/edit_playlist", endpoint)
        return true
    }

    private suspend fun write(endpoint: String, body: JsonObject) {
        guard.check()
        withContext(Dispatchers.IO) { innerTube.call(ClientProfiles.TV, endpoint, body) }
    }

    private fun likeBody(videoId: String) = buildJsonObject { putJsonObject("target") { put("videoId", videoId) } }

    private fun subscribeBody(channelId: String, params: String) = buildJsonObject {
        putJsonArray("channelIds") { add(channelId) }
        put("params", params)
    }

    companion object {
        /** YouTube.js `InteractionManager.subscribe`/`unsubscribe`. Seen on Android VR channel pages too. */
        const val SUBSCRIBE_PARAMS = "EgIIAhgA"
        const val UNSUBSCRIBE_PARAMS = "CgIIAhgA"
    }
}

object WatchLaterParser {
    /** The `playlistEditEndpoint` that removes [videoId] from Watch later, ready to send as a request body. */
    fun removeEndpoint(root: JsonElement, videoId: String): JsonObject? {
        val tile = findTile(root, videoId) ?: return null
        val ep = findRemove(tile) ?: return null
        val setVideoId = ((ep["actions"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("setVideoId")
            ?.let { (it as? JsonPrimitive)?.content } ?: return null
        return buildJsonObject {
            put("playlistId", "WL")
            putJsonArray("actions") { addJsonObject { put("action", "ACTION_REMOVE_VIDEO"); put("setVideoId", setVideoId) } }
            // Sent as the response gives it, still percent-encoded, as YouTube.js does.
            (ep["params"] as? JsonPrimitive)?.content?.let { put("params", it) }
        }
    }

    private fun findTile(e: JsonElement, videoId: String): JsonObject? = when (e) {
        is JsonObject -> (e["tileRenderer"] as? JsonObject)?.takeIf { (it["contentId"] as? JsonPrimitive)?.content == videoId }
            ?: e.values.firstNotNullOfOrNull { findTile(it, videoId) }
        is JsonArray -> e.firstNotNullOfOrNull { findTile(it, videoId) }
        else -> null
    }

    private fun findRemove(e: JsonElement): JsonObject? = when (e) {
        is JsonObject -> (e["playlistEditEndpoint"] as? JsonObject)?.takeIf { ep ->
            ((ep["actions"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("action")
                ?.let { (it as? JsonPrimitive)?.content } == "ACTION_REMOVE_VIDEO"
        } ?: e.values.firstNotNullOfOrNull { findRemove(it) }
        is JsonArray -> e.firstNotNullOfOrNull { findRemove(it) }
        else -> null
    }
}
