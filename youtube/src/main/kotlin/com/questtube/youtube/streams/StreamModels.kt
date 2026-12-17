package com.questtube.youtube.streams

/** One downloadable stream: video-only, audio-only, or muxed. */
data class StreamFormat(
    val itag: Int,
    /** `video/webm; codecs="vp9"` */
    val mimeType: String?,
    val width: Int?,
    val height: Int?,
    val fps: Int?,
    val bitrate: Long?,
    val contentLength: Long?,
    /** A direct URL, or null when the format only has a `signatureCipher` that needs solving. */
    val url: String?,
    val needsSignatureSolving: Boolean,
    /** The raw `signatureCipher` (`s=…&sp=…&url=…`) when [needsSignatureSolving]. */
    val signatureCipher: String? = null,
    /** The URL carries an `n` parameter. Unsolved, YouTube throttles or refuses it. */
    val hasNParameter: Boolean,
    /** `RECTANGULAR`, `EQUIRECTANGULAR`, `EQUIRECTANGULAR_THREED_TOP_BOTTOM`, `MESH`… as YouTube names it. */
    val projection: String? = null,
    val stereoLayout: String? = null,
    val audioTrack: String? = null,
    val isHdr: Boolean = false,
    /** Byte ranges for building a DASH manifest. */
    val initRange: LongRange? = null,
    val indexRange: LongRange? = null,
) {
    val isVideo get() = mimeType?.startsWith("video/") == true && width != null
    val isAudio get() = mimeType?.startsWith("audio/") == true
    /** `av01`, `vp9`, `avc1`, `opus`, `mp4a` */
    val codec: String? get() = mimeType?.substringAfter("codecs=\"", "")?.substringBefore('"')?.substringBefore('.')?.ifEmpty { null }
}

data class ResolvedStreams(
    val videoId: String,
    val resolver: String,
    val durationSeconds: Long?,
    val isLive: Boolean,
    val formats: List<StreamFormat>,
    val hlsManifestUrl: String? = null,
    val dashManifestUrl: String? = null,
) {
    val video get() = formats.filter { it.isVideo }
    val audio get() = formats.filter { it.isAudio }
    val highest get() = video.maxWithOrNull(compareBy<StreamFormat>({ it.height ?: 0 }, { it.fps ?: 0 }, { it.bitrate ?: 0 }))
}

/** Why a resolver produced nothing. */
enum class StreamFailure {
    /** "Sign in to confirm you're not a bot". About the network address, not the video (risk R23). */
    BOT_CHECK,
    /** Age-restricted, made for kids, private, region-locked, members-only… YouTube's reason is in the message. */
    UNPLAYABLE,
    /** Anything else: network, parse, HTTP status. */
    ERROR,
}

/**
 * [withoutVisitorId]: the refused request carried no visitor ID. A fresh install's first request is
 * refused that way, and the refusal hands one out (P2-2), so it does not mean the address is blocked.
 */
class StreamException(
    val failure: StreamFailure,
    message: String,
    val withoutVisitorId: Boolean = false,
) : Exception(message)

/** Turns a video ID into something playable (architecture §4.5). */
interface StreamResolver {
    val name: String
    suspend fun resolve(videoId: String): ResolvedStreams
}
