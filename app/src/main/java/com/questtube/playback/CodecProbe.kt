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

    private fun maxFps(v: MediaCodecInfo.VideoCapabilities, w: Int, h: Int): String =
        if (!v.isSizeSupported(w, h)) "none" else v.getSupportedFrameRatesFor(w, h).upper.let { "%.0f".format(it) }
}
