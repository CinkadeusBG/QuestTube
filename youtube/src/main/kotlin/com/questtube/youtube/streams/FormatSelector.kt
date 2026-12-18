package com.questtube.youtube.streams

/** The video and audio streams chosen for one playback. */
data class Selection(val video: StreamFormat, val audio: StreamFormat)

/**
 * Format selection (architecture section 5): the highest resolution the decoder accepts at its exact size
 * and frame rate, no higher than [maxHeight] when the quality menu set one. At equal height the higher
 * frame rate, then AV1, VP9, H.264. HDR is skipped in v1. Only formats a DASH manifest can be built from
 * (a URL and both byte ranges) count. Audio: Opus, then AAC, highest bitrate, the original track when a
 * video has several.
 */
object FormatSelector {
    private val CODEC_RANK = mapOf("av01" to 3, "vp9" to 2, "avc1" to 1)
    private val AUDIO_RANK = mapOf("opus" to 2, "mp4a" to 1)

    /**
     * The heights the quality menu offers (P5-5): every height [select] could pick, highest first. Each
     * entry, given as `maxHeight`, selects a format of exactly that height.
     */
    fun qualities(
        streams: ResolvedStreams,
        decodable: (codec: String, width: Int, height: Int, fps: Double) -> Boolean,
    ): List<Int> = playableVideo(streams, decodable).mapNotNull { it.height }.distinct().sortedDescending()

    private fun playableVideo(streams: ResolvedStreams, decodable: (String, Int, Int, Double) -> Boolean) = streams.video
        .filter { usable(it) && !it.isHdr && (it.codec in CODEC_RANK) }
        .filter { decodable(it.codec!!, it.width!!, it.height!!, (it.fps ?: 30).toDouble()) }

    fun select(
        streams: ResolvedStreams,
        maxHeight: Int? = null,
        decodable: (codec: String, width: Int, height: Int, fps: Double) -> Boolean,
    ): Selection? {
        val video = playableVideo(streams, decodable)
            .filter { maxHeight == null || (it.height ?: 0) <= maxHeight }
            .maxWithOrNull(compareBy({ it.height ?: 0 }, { it.fps ?: 0 }, { CODEC_RANK[it.codec] ?: 0 }, { it.bitrate ?: 0 }))
            ?: return null
        val audioCandidates = streams.audio.filter { usable(it) && it.codec in AUDIO_RANK }
        val original = audioCandidates.filter { it.audioTrack == null || it.audioTrack.contains("original", ignoreCase = true) }
        val audio = (original.ifEmpty { audioCandidates })
            .maxWithOrNull(compareBy({ AUDIO_RANK[it.codec] ?: 0 }, { it.bitrate ?: 0 }))
            ?: return null
        return Selection(video, audio)
    }

    private fun usable(f: StreamFormat) =
        f.url != null && !f.needsSignatureSolving && f.initRange != null && f.indexRange != null
}
