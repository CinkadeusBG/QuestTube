package com.questtube.youtube.streams

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream

/**
 * Resolver 2: NewPipeExtractor, signed out. It makes its own requests and solves the player script
 * itself. Its HTTP goes through [SerialDownloader]: one request at a time, no retries.
 * API read from the v0.27.1 jar with javap, 17 Dec 2026. It exposes no projection or stereo data.
 */
class NewPipeResolver(http: OkHttpClient = OkHttpClient()) : StreamResolver {
    override val name = "newpipe"

    init {
        synchronized(NewPipeResolver::class.java) {
            if (NewPipe.getDownloader() == null) NewPipe.init(SerialDownloader(http), Localization("en", "US"), ContentCountry("US"))
        }
    }

    /** How many HTTP requests NewPipe has made in this process. For the spike report. */
    val requestCount get() = (NewPipe.getDownloader() as? SerialDownloader)?.count ?: 0

    override suspend fun resolve(videoId: String): ResolvedStreams = withContext(Dispatchers.IO) {
        val info = try {
            StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        } catch (e: ReCaptchaException) {
            throw StreamException(StreamFailure.BOT_CHECK, "NewPipe: ${e.message}")
        } catch (e: AgeRestrictedContentException) {
            throw StreamException(StreamFailure.UNPLAYABLE, "NewPipe: age restricted: ${e.message}")
        } catch (e: ContentNotAvailableException) {
            val bot = e.message?.contains("bot", ignoreCase = true) == true
            throw StreamException(if (bot) StreamFailure.BOT_CHECK else StreamFailure.UNPLAYABLE, "NewPipe: ${e.javaClass.simpleName}: ${e.message}")
        } catch (e: Exception) {
            throw StreamException(StreamFailure.ERROR, "NewPipe: ${e.javaClass.simpleName}: ${e.message}")
        }
        val formats = (info.videoOnlyStreams + info.videoStreams).map(::video) + info.audioStreams.map(::audio)
        ResolvedStreams(
            videoId = videoId,
            resolver = name,
            durationSeconds = info.duration.takeIf { it > 0 },
            isLive = info.streamType == StreamType.LIVE_STREAM,
            formats = formats,
            hlsManifestUrl = info.hlsUrl.ifEmpty { null },
            dashManifestUrl = info.dashMpdUrl.ifEmpty { null },
        )
    }

    private fun video(v: VideoStream) = StreamFormat(
        itag = v.itag,
        mimeType = "${v.format?.mimeType ?: "video/?"}; codecs=\"${v.codec ?: ""}\"",
        width = v.width.takeIf { it > 0 },
        height = v.height.takeIf { it > 0 },
        fps = v.fps.takeIf { it > 0 },
        bitrate = v.bitrate.toLong().takeIf { it > 0 },
        contentLength = v.itagItem?.contentLength?.takeIf { it > 0 },
        url = urlOf(v),
        needsSignatureSolving = false, // NewPipe has already solved it
        hasNParameter = false,
        initRange = range(v.initStart, v.initEnd),
        indexRange = range(v.indexStart, v.indexEnd),
    )

    private fun audio(a: AudioStream) = StreamFormat(
        itag = a.itag,
        mimeType = "${a.format?.mimeType ?: "audio/?"}; codecs=\"${a.codec ?: ""}\"",
        width = null, height = null, fps = null,
        bitrate = a.bitrate.toLong().takeIf { it > 0 },
        contentLength = a.itagItem?.contentLength?.takeIf { it > 0 },
        url = urlOf(a),
        needsSignatureSolving = false,
        hasNParameter = false,
        audioTrack = a.audioTrackName,
        initRange = range(a.initStart, a.initEnd),
        indexRange = range(a.indexStart, a.indexEnd),
    )

    private fun urlOf(s: Stream) = if (s.isUrl) s.content else null
    private fun range(start: Int, end: Int) = if (start >= 0 && end > start) start.toLong()..end.toLong() else null
}

/** NewPipe's HTTP, on OkHttp. Serial, no retries, and a 429 is reported as a bot check as NewPipe expects. */
private class SerialDownloader(private val http: OkHttpClient) : Downloader() {
    @Volatile var count = 0

    @Synchronized
    override fun execute(request: Request): Response {
        count++
        val body = request.dataToSend()?.let { data ->
            val type = request.headers()["Content-Type"]?.firstOrNull()?.toMediaTypeOrNull()
            data.toRequestBody(type)
        }
        val builder = okhttp3.Request.Builder().url(request.url()).method(request.httpMethod(), body)
        builder.header("User-Agent", com.questtube.youtube.ClientProfiles.WEB.userAgent)
        request.headers().forEach { (name, values) ->
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }
        http.newCall(builder.build()).execute().use { r ->
            if (r.code == 429) throw ReCaptchaException("HTTP 429 from YouTube", request.url())
            return Response(r.code, r.message, r.headers.toMultimap(), r.body?.string(), r.request.url.toString())
        }
    }
}
