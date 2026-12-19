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
    suspend fun saveToWatchLater(videoId: String) = addToPlaylist(WATCH_LATER, videoId)
    suspend fun removeFromWatchLater(videoId: String) = removeFromPlaylist(WATCH_LATER, videoId)
    /** [playlistId] without the `VL` prefix: `PL…`, or `WL` for Watch later. */
    suspend fun addToPlaylist(playlistId: String, videoId: String)
    /** Takes every entry of [videoId] off the playlist, wherever it sits in it. */
    suspend fun removeFromPlaylist(playlistId: String, videoId: String)
    /** The account's playlists, Watch later first, each saying whether it holds [videoId]. Read-only. */
    suspend fun playlistOptions(videoId: String): List<PlaylistOption>

    companion object {
        const val WATCH_LATER = "WL"
    }
}

/** One row of the "Save to playlist" dialog. */
data class PlaylistOption(val playlistId: String, val title: String, val contains: Boolean)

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

    override suspend fun addToPlaylist(playlistId: String, videoId: String) = write("browse/edit_playlist", buildJsonObject {
        put("playlistId", playlistId.removePrefix("VL"))
        putJsonArray("actions") { addJsonObject { put("action", "ACTION_ADD_VIDEO"); put("addedVideoId", videoId) } }
    })

    /**
     * By video ID, so the video need not be found in the list first (it was looked up on the first page of
     * Watch later before, and a video further down could not be removed: issue #8). The same action the
     * TizenTube TV client and the Kodi YouTube add-on send on the TV client (read 18 Dec 2026).
     */
    override suspend fun removeFromPlaylist(playlistId: String, videoId: String) = write("browse/edit_playlist", buildJsonObject {
        put("playlistId", playlistId.removePrefix("VL"))
        putJsonArray("actions") { addJsonObject { put("action", "ACTION_REMOVE_VIDEO_BY_VIDEO_ID"); put("removedVideoId", videoId) } }
    })

    /** `playlist/get_add_to_playlist`, the TV app's "Save to playlist" dialog (Kodi YouTube add-on, read 18 Dec 2026). */
    override suspend fun playlistOptions(videoId: String): List<PlaylistOption> = withContext(Dispatchers.IO) {
        PlaylistOptionsParser.parse(innerTube.call(ClientProfiles.TV, "playlist/get_add_to_playlist", buildJsonObject {
            putJsonArray("videoIds") { add(videoId) }
        }).json)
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

object PlaylistOptionsParser {
    /** Every `playlistAddToOptionRenderer` in document order; `containsSelectedVideos` "ALL" means it holds the video. */
    fun parse(root: JsonElement): List<PlaylistOption> = buildList { collect(root, this) }

    private fun collect(e: JsonElement, out: MutableList<PlaylistOption>) {
        when (e) {
            is JsonObject -> {
                val o = e["playlistAddToOptionRenderer"] as? JsonObject
                val id = (o?.get("playlistId") as? JsonPrimitive)?.content
                if (o != null && id != null) {
                    out += PlaylistOption(id, text(o["title"]) ?: id, (o["containsSelectedVideos"] as? JsonPrimitive)?.content == "ALL")
                } else e.values.forEach { collect(it, out) }
            }
            is JsonArray -> e.forEach { collect(it, out) }
            else -> {}
        }
    }

    private fun text(e: JsonElement?): String? {
        val o = e as? JsonObject ?: return null
        (o["simpleText"] as? JsonPrimitive)?.content?.let { return it }
        return (o["runs"] as? JsonArray)?.joinToString("") { ((it as? JsonObject)?.get("text") as? JsonPrimitive)?.content ?: "" }
    }
}
