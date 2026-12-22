package com.questtube.playback

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.util.Log
import com.questtube.QuestLog

/**
 * The headset's hardware video decoders, and whether each one accepts a format's exact size and frame
 * rate. Format selection asks [accepts] for every candidate; it never compares against one "largest size"
 * (architecture, section 5).
 */
object CodecProbe {
    private val tag = QuestLog.tag("Codec")

    /** YouTube's codec names, as `StreamFormat.codec` gives them, to Android MIME types. */
    val MIME = mapOf(
        "av01" to "video/av01",
        "vp9" to "video/x-vnd.on2.vp9",
        "vp09" to "video/x-vnd.on2.vp9",
        "avc1" to "video/avc",
    )

    private val decoders: Map<String, MediaCodecInfo> by lazy {
        val all = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder && it.isHardwareAccelerated }
        MIME.values.distinct().mapNotNull { mime ->
            all.firstOrNull { info -> info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }?.let { mime to it }
        }.toMap()
    }

    /** The hardware decoder for a YouTube codec name, or null when there is none. */
    fun decoderFor(codec: String): MediaCodecInfo? = MIME[codec]?.let { decoders[it] }

    fun accepts(codec: String, width: Int, height: Int, fps: Double): Boolean {
        val mime = MIME[codec] ?: return false
        val caps = decoderFor(codec)?.getCapabilitiesForType(mime)?.videoCapabilities ?: return false
        return caps.areSizeAndRateSupported(width, height, fps)
    }

    /** One line per codec with its hardware decoder and limits. Logged at startup. */
    fun logDecoders() {
        for ((codec, mime) in listOf("av01" to "video/av01", "vp9" to "video/x-vnd.on2.vp9", "avc1" to "video/avc")) {
            val info = decoders[mime]
            if (info == null) {
                Log.i(tag, "$codec: no hardware decoder")
                continue
            }
            val v = info.getCapabilitiesForType(mime).videoCapabilities
            Log.i(
                tag,
                "$codec: ${info.name}, widths ${v.supportedWidths}, heights ${v.supportedHeights}, " +
                    "fps ${v.supportedFrameRates}, 7680x4320 at up to ${maxFps(v, 7680, 4320)}, " +
                    "3840x2160 at up to ${maxFps(v, 3840, 2160)}",
            )
        }
    }

    /**
     * P10-0: what a file from a media server may hold beyond YouTube's three video codecs. One line for
     * HEVC and one for the sound decoders, hardware or not, since sound is decoded in software anyway.
     * These are not in [MIME]: YouTube's format selection must not start choosing by them.
     */
    fun logLocalMediaDecoders() {
        val all = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { !it.isEncoder }
        fun decoder(mime: String) = all.firstOrNull { info -> info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }
        val hevc = all.firstOrNull { it.isHardwareAccelerated && it.supportedTypes.any { t -> t.equals("video/hevc", ignoreCase = true) } }
        if (hevc == null) Log.i(tag, "hevc: no hardware decoder") else {
            val v = hevc.getCapabilitiesForType("video/hevc").videoCapabilities
            Log.i(tag, "hevc: ${hevc.name}, 7680x4320 at up to ${maxFps(v, 7680, 4320)}, 3840x2160 at up to ${maxFps(v, 3840, 2160)}")
        }
        for (mime in listOf("video/mpeg2", "video/mp4v-es", "video/wvc1", "video/x-vnd.on2.vp8")) {
            Log.i(tag, "$mime: ${decoder(mime)?.let { it.name + if (it.isHardwareAccelerated) " (hardware)" else " (software)" } ?: "no decoder"}")
        }
        Log.i(tag, "audio decoders: " + AUDIO.joinToString(", ") { (name, mime) -> "$name ${decoder(mime)?.name ?: "NONE"}" })
    }

    /** Sound formats a film file is likely to carry, by Android's MIME types. */
    private val AUDIO = listOf(
        "aac" to "audio/mp4a-latm", "mp3" to "audio/mpeg", "opus" to "audio/opus", "vorbis" to "audio/vorbis", "flac" to "audio/flac",
        "ac3" to "audio/ac3", "eac3" to "audio/eac3", "eac3-joc" to "audio/eac3-joc", "ac4" to "audio/ac4",
        "dts" to "audio/vnd.dts", "dts-hd" to "audio/vnd.dts.hd", "truehd" to "audio/true-hd",
    )

    private fun maxFps(v: MediaCodecInfo.VideoCapabilities, w: Int, h: Int): String =
        if (!v.isSizeSupported(w, h)) "none" else v.getSupportedFrameRatesFor(w, h).upper.let { "%.0f".format(it) }
}
