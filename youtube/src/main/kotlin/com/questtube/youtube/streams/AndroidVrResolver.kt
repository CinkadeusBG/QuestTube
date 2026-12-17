package com.questtube.youtube.streams

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.innertube.InnerTubeException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Resolver 1: the Android VR client, signed out, one `player` request.
 * Request body per yt-dlp `_video.py` (`_generate_player_context`, `_get_checkok_params`), read 17 Dec 2026.
 */
class AndroidVrResolver(private val innerTube: InnerTube) : StreamResolver {
    override val name = "android_vr"

    override suspend fun resolve(videoId: String): ResolvedStreams = withContext(Dispatchers.IO) {
        val hadVisitorId = innerTube.hasVisitorId()
        val root = try {
            innerTube.call(ClientProfiles.ANDROID_VR, "player", playerBody(videoId)).json
        } catch (e: InnerTubeException) {
            throw StreamException(StreamFailure.ERROR, e.message ?: "player failed")
        }
        try {
            PlayerResponseParser.parse(videoId, name, root)
        } catch (e: StreamException) {
            if (e.failure == StreamFailure.BOT_CHECK && !hadVisitorId) {
                throw StreamException(e.failure, e.message ?: "bot check", withoutVisitorId = true)
            }
            throw e
        }
    }

    companion object {
        fun playerBody(videoId: String) = buildJsonObject {
            put("videoId", videoId)
            putJsonObject("playbackContext") {
                putJsonObject("contentPlaybackContext") { put("html5Preference", "HTML5_PREF_WANTS") }
            }
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
    }
}

/** Reads an InnerTube `player` response: playability, then `streamingData`. */
object PlayerResponseParser {
    fun parse(videoId: String, resolver: String, root: JsonObject): ResolvedStreams {
        val playability = root.obj("playabilityStatus")
        val status = playability?.str("status")
        if (status != "OK") {
            val reason = playability?.str("reason")
                ?: playability?.obj("errorScreen")?.let { com.questtube.youtube.innertube.JsonTree.objects(it).firstNotNullOfOrNull { o -> com.questtube.youtube.innertube.JsonTree.text(o["reason"]) } }
                ?: "no reason given"
            val failure = if (reason.contains("not a bot", ignoreCase = true)) StreamFailure.BOT_CHECK else StreamFailure.UNPLAYABLE
            throw StreamException(failure, "${status ?: "no status"}: $reason")
        }
        val sd = root.obj("streamingData") ?: throw StreamException(StreamFailure.ERROR, "OK but no streamingData")
        val formats = listOf("formats", "adaptiveFormats").flatMap { key ->
            (sd[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::format) }
        }
        val details = root.obj("videoDetails")
        return ResolvedStreams(
            videoId = videoId,
            resolver = resolver,
            durationSeconds = details?.str("lengthSeconds")?.toLongOrNull(),
            isLive = details?.get("isLive")?.let { (it as? JsonPrimitive)?.content == "true" } == true,
            formats = formats,
            hlsManifestUrl = sd.str("hlsManifestUrl"),
            dashManifestUrl = sd.str("dashManifestUrl"),
        )
    }

    private fun format(f: JsonObject): StreamFormat? {
        val itag = f.str("itag")?.toIntOrNull() ?: return null
        val url = f.str("url")
        val cipher = f.str("signatureCipher") ?: f.str("cipher")
        val mime = f.str("mimeType")
        return StreamFormat(
            itag = itag,
            mimeType = mime,
            width = f.str("width")?.toIntOrNull(),
            height = f.str("height")?.toIntOrNull(),
            fps = f.str("fps")?.toIntOrNull(),
            bitrate = f.str("bitrate")?.toLongOrNull(),
            contentLength = f.str("contentLength")?.toLongOrNull(),
            url = url,
            needsSignatureSolving = url == null && cipher != null,
            signatureCipher = if (url == null) cipher else null,
            hasNParameter = (url ?: cipher)?.let { Regex("""[?&]n=""").containsMatchIn(java.net.URLDecoder.decode(it, Charsets.UTF_8)) } == true,
            projection = f.str("projectionType"),
            stereoLayout = f.str("stereoLayout"),
            audioTrack = f.obj("audioTrack")?.str("displayName"),
            isHdr = f.obj("colorInfo")?.str("transferCharacteristics")?.let { it.contains("SMPTEST2084") || it.contains("ARIB") } == true,
            initRange = f.obj("initRange")?.let(::range),
            indexRange = f.obj("indexRange")?.let(::range),
        )
    }

    private fun range(o: JsonObject): LongRange? {
        val s = o.str("start")?.toLongOrNull() ?: return null
        val e = o.str("end")?.toLongOrNull() ?: return null
        return s..e
    }

    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content
}
