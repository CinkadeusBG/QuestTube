package com.questtube.playback

/**
 * What a file from a media server holds, as the player reads it before anything is decoded (Phase 10). A
 * YouTube stream is chosen to fit the headset beforehand; a file is whatever it is, and this is where a
 * picture or a sound the headset has no decoder for shows. Pure, so it is tested on the PC.
 */
data class FileTracks(val video: List<Track>, val audio: List<Track>) {
    /** One track. [mime] is the sample type the player names ("video/avc"); [playable] is whether a decoder here takes it. */
    data class Track(
        val mime: String?,
        val playable: Boolean,
        val chosen: Boolean,
        val width: Int = 0,
        val height: Int = 0,
        val frameRate: Float = 0f,
        /** A pixel's width over its height: not 1 for anamorphic video. */
        val pixelRatio: Float = 1f,
        /** How far the picture is turned when shown, in degrees. */
        val rotation: Int = 0,
        val channels: Int = 0,
        val hdr: Boolean = false,
    )

    /** The picture that will play: the track the player chose, else the first it can decode. */
    val picture: Track? get() = video.firstOrNull { it.chosen } ?: video.firstOrNull { it.playable }
    val sound: Track? get() = audio.firstOrNull { it.chosen } ?: audio.firstOrNull { it.playable }

    /** The file has a picture and none of it can be decoded here. */
    val pictureCantPlay: Boolean get() = video.isNotEmpty() && video.none { it.playable }
    /** The file has sound and none of it can be decoded here: it would play silent. */
    val soundCantPlay: Boolean get() = audio.isNotEmpty() && audio.none { it.playable }

    /** The picture's size as it is shown: pixels made square, and turned if the file says so. Null when unknown. */
    val shownSize: Pair<Int, Int>? get() {
        val t = picture ?: video.firstOrNull() ?: return null
        if (t.width <= 0 || t.height <= 0) return null
        val w = Math.round(t.width * (if (t.pixelRatio > 0f) t.pixelRatio else 1f))
        return if (t.rotation % 180 != 0) t.height to w else w to t.height
    }

    /** With [fps] as the picture's frame rate where the file stated none (Matroska): the rate the player measured. */
    fun withFrameRate(fps: Float?): FileTracks {
        val shown = picture ?: return this
        if (fps == null || fps <= 0f || shown.frameRate > 0f) return this
        return copy(video = video.map { if (it === shown) it.copy(frameRate = fps) else it })
    }

    /** "H.264 · 1920×1080 · 24 fps", or null when the file has no picture. */
    fun pictureLine(): String? = (picture ?: video.firstOrNull())?.let { t ->
        listOfNotNull(
            CodecNames.of(t.mime),
            if (t.width > 0 && t.height > 0) "${t.width}×${t.height}" else null,
            t.frameRate.takeIf { it > 0f }?.let { "${trim(it)} fps" },
            if (t.hdr) "HDR" else null,
        ).joinToString(" · ")
    }

    /** "Dolby Digital · 5.1", or null when the file has no sound. */
    fun soundLine(): String? = (sound ?: audio.firstOrNull())?.let { t ->
        listOfNotNull(CodecNames.of(t.mime), layout(t.channels)).joinToString(" · ")
    }

    /** Why this file cannot play here, in words for the screen; null when it can. Sound alone is not a reason: see [silentReason]. */
    fun cantPlayReason(): String? =
        if (pictureCantPlay) "This file can't play here: the headset has no decoder for its picture (${CodecNames.of(video.first().mime)})." else null

    /** What to say when only the sound cannot be decoded; null when the sound plays, or there is none. */
    fun silentReason(): String? =
        if (!pictureCantPlay && soundCantPlay) "The headset has no decoder for this file's sound (${audio.map { CodecNames.of(it.mime) }.distinct().joinToString(", ")})." else null

    private fun layout(channels: Int): String? = when (channels) {
        0 -> null; 1 -> "mono"; 2 -> "stereo"; 6 -> "5.1"; 8 -> "7.1"; else -> "$channels channels"
    }

    private fun trim(rate: Float): String = "%.3f".format(java.util.Locale.US, rate).trimEnd('0').trimEnd('.')
}

/** A codec's name as people say it, from the sample type the player gives. An unknown one is shown as it is. */
object CodecNames {
    fun of(mime: String?): String = when (mime?.lowercase()) {
        null, "" -> "unknown"
        "video/avc" -> "H.264"
        "video/hevc" -> "HEVC"
        "video/av01" -> "AV1"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/mpeg2" -> "MPEG-2"
        "video/mpeg" -> "MPEG-1"
        "video/mp4v-es" -> "MPEG-4 (Xvid, DivX)"
        "video/wvc1" -> "VC-1"
        "video/dolby-vision" -> "Dolby Vision"
        "video/3gpp" -> "H.263"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/mpeg-l2" -> "MP2"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/flac" -> "FLAC"
        "audio/ac3" -> "Dolby Digital"
        "audio/eac3" -> "Dolby Digital Plus"
        "audio/eac3-joc" -> "Dolby Atmos"
        "audio/ac4" -> "Dolby AC-4"
        "audio/true-hd" -> "Dolby TrueHD"
        "audio/vnd.dts" -> "DTS"
        "audio/vnd.dts.hd" -> "DTS-HD"
        "audio/vnd.dts.hd;profile=lbr" -> "DTS Express"
        "audio/vnd.dts.uhd;profile=p2" -> "DTS:X"
        "audio/raw" -> "PCM"
        "audio/alac" -> "ALAC"
        else -> mime.substringAfter('/')
    }
}
