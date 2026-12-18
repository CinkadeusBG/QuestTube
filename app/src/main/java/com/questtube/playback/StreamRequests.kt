package com.questtube.playback

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import com.questtube.youtube.ClientProfiles
import java.util.concurrent.atomic.AtomicLong

/**
 * R29 (P7-5): fetches a stream signed for the visionOS app (`c=VISIONOS`) the way NewPipe's own player
 * does (`YoutubeHttpDataSource`, TeamNewPipe/NewPipe dev, read 18 Dec 2026): a POST with the two-byte
 * body `78 00`, a request number `rn` counting up, `TE: trailers`, and the visionOS user agent.
 * QuestTube used to send plain GETs with a desktop Chrome agent. Other URLs pass through unchanged.
 * One instance per playback session, so `rn` counts that session's requests.
 */
@UnstableApi
class StreamRequests {
    private val requestNumber = AtomicLong(0)

    /** Requests rewritten so far in this session. */
    val count: Long get() = requestNumber.get()

    fun transform(spec: DataSpec): DataSpec {
        val url = spec.uri.toString()
        if (spec.uri.path?.startsWith("/videoplayback") != true) return spec
        val userAgent = ClientProfiles.streamUserAgent(url) ?: return spec
        val n = requestNumber.getAndIncrement()
        val uri = if (url.contains("&rn=")) spec.uri else Uri.parse("$url&rn=$n")
        if (n == 0L) android.util.Log.i(com.questtube.QuestLog.tag("Playback"), "stream requests: POST, rn from 0, agent ${userAgent.substringBefore('/')}")
        return spec.buildUpon()
            .setUri(uri)
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(POST_BODY)
            .setHttpRequestHeaders(spec.httpRequestHeaders + mapOf("User-Agent" to userAgent, "TE" to "trailers"))
            .build()
    }

    private companion object {
        val POST_BODY = byteArrayOf(0x78, 0)
    }
}
