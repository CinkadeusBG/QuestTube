package com.questtube.youtube.cli

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.streams.AndroidVrResolver
import com.questtube.youtube.streams.NewPipeResolver
import com.questtube.youtube.streams.ResolvedStreams
import com.questtube.youtube.streams.StreamException
import com.questtube.youtube.streams.StreamFormat
import com.questtube.youtube.streams.StreamResolver
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private const val DOWNLOAD_BYTES = 20L * 1024 * 1024

/**
 * `resolve VIDEO_ID... [--resolver android_vr|newpipe|both] [--download] [--formats] [--range ITAG:START+LENGTH]`
 *
 * The P1-6 spike. Per video and resolver: highest resolution, codecs, projection, whether URLs need
 * solving, live manifests, and with `--download` a timed 20 MB ranged download of the top video format
 * compared with its playback bitrate. Videos are done one after another. A bot check stops the run for
 * that resolver, since it is about the address and every later request would meet it too (R23).
 */
internal fun resolveCommand(args: List<String>): Int = runBlocking {
    val ids = args.filter { !it.startsWith("--") && it.length == 11 }
    if (ids.isEmpty()) { System.err.println("resolve needs one or more 11-character video IDs"); return@runBlocking 2 }
    val which = args.indexOf("--resolver").takeIf { it >= 0 }?.let { args.getOrNull(it + 1) } ?: "both"
    val resolvers = buildList<StreamResolver> {
        if (which == "android_vr" || which == "both") add(AndroidVrResolver(innerTube()))
        if (which == "newpipe" || which == "both") add(NewPipeResolver())
    }
    val download = "--download" in args
    chunkBytes = args.indexOf("--chunk-mb").takeIf { it >= 0 }?.let { args.getOrNull(it + 1)?.toLongOrNull() }?.let { it * 1024 * 1024 }
    val botChecked = mutableSetOf<String>()
    var failures = 0
    for (id in ids) {
        for (r in resolvers) {
            if (r.name in botChecked) { println("$id | ${r.name} | SKIPPED, bot check earlier in this run"); continue }
            val line = StringBuilder("$id | ${r.name} | ")
            try {
                val s = r.resolve(id)
                line.append(summary(s))
                if ("--formats" in args) s.formats.forEach { println("    ${describe(it)}") }
                if (download) line.append(" | ").append(downloadTest(s, r.name))
                if ("--late" in args) line.append(" | ").append(lateRangeTest(s, r.name))
                args.indexOf("--range").takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }?.let { line.append(" | ").append(rangeTest(s, it)) }
            } catch (e: StreamException) {
                line.append("${e.failure}: ${e.message?.take(160)}")
                if (e.failure == com.questtube.youtube.streams.StreamFailure.BOT_CHECK) botChecked += r.name
                failures++
            }
            println(line)
            Thread.sleep(2000)
        }
    }
    (resolvers.firstOrNull { it is NewPipeResolver } as? NewPipeResolver)?.let { println("-- NewPipe made ${it.requestCount} HTTP requests") }
    if (failures == 0) 0 else 1
}

private fun summary(s: ResolvedStreams): String {
    val top = s.highest
    val codecs = s.video.mapNotNull { it.codec }.distinct().sorted().joinToString(",")
    val topPerCodec = s.video.groupBy { it.codec }.map { (c, fs) -> "$c ${fs.maxOf { it.height ?: 0 }}p" }.sorted().joinToString(" ")
    val projections = s.video.mapNotNull { it.projection }.distinct().joinToString(",").ifEmpty { "-" }
    val stereo = s.video.mapNotNull { it.stereoLayout }.distinct().joinToString(",").ifEmpty { "-" }
    val cipher = s.formats.count { it.needsSignatureSolving }
    val nParam = s.formats.count { it.hasNParameter }
    val hdr = s.video.count { it.isHdr }
    return buildString {
        append(if (s.isLive) "LIVE " else "")
        append("top ${top?.width}x${top?.height}@${top?.fps} ${top?.codec}")
        append(" | video codecs $codecs ($topPerCodec)")
        append(" | ${s.video.size}v ${s.audio.size}a, hdr $hdr")
        append(" | projection $projections, stereo $stereo")
        append(" | cipher $cipher, n-param $nParam")
        append(" | dur ${s.durationSeconds}s")
        if (s.hlsManifestUrl != null) append(" | HLS")
        if (s.dashManifestUrl != null) append(" | DASH")
    }
}

private fun describe(f: StreamFormat) =
    "itag ${f.itag} ${f.mimeType} ${f.width ?: ""}x${f.height ?: ""}@${f.fps ?: ""} ${f.bitrate}bps len=${f.contentLength} " +
        "proj=${f.projection ?: "-"} stereo=${f.stereoLayout ?: "-"} hdr=${f.isHdr} url=${f.url != null} cipher=${f.needsSignatureSolving} n=${f.hasNParameter}"

/**
 * P2-3: one 1 MB request from the middle of the top SDR video file. Android VR URLs were refused on the
 * headset after about a minute of video; this asks for a range well past that, once, no retry.
 */
internal fun lateRangeTest(s: ResolvedStreams, resolver: String): String {
    val target = s.video.filter { !it.isHdr && it.url != null }.maxWithOrNull(compareBy({ it.height ?: 0 }, { it.fps ?: 0 }, { it.bitrate ?: 0 }))
        ?: return "late n/a (no direct URL)"
    val len = target.contentLength ?: return "late n/a (no length)"
    val from = len / 2
    val sep = if ('?' in target.url!!) '&' else '?'
    val ua = if (resolver == "android_vr") ClientProfiles.ANDROID_VR.userAgent else ClientProfiles.WEB.userAgent
    val req = Request.Builder().url("${target.url}${sep}range=$from-${from + 1_048_575}").header("User-Agent", ua).build()
    return try {
        dlClient.newCall(req).execute().use { r -> "late range ${target.height}p at ${from / 1_000_000} MB: HTTP ${r.code}" }
    } catch (e: java.io.IOException) {
        "late range failed: ${e.javaClass.simpleName}"
    }
}

/**
 * R29 (P7-5): `--range ITAG:START+LENGTH` asks once for that byte range of that format, as the app now
 * does for `VISIONOS` URLs (POST with `78 00`, `rn=0`, `TE: trailers`, the agent from
 * [ClientProfiles.streamUserAgent]), with the range in a `Range` header. To tell a range refused to
 * everyone from one refused only to the headset. One request, no retry.
 */
internal fun rangeTest(s: ResolvedStreams, spec: String): String {
    val m = Regex("""(\d+):(\d+)\+(\d+)""").matchEntire(spec) ?: return "range: expected ITAG:START+LENGTH"
    val (itag, start, length) = m.destructured
    val f = s.formats.firstOrNull { it.itag == itag.toInt() && it.url != null } ?: return "range: no itag $itag"
    val url = f.url!!
    val ua = ClientProfiles.streamUserAgent(url) ?: ClientProfiles.WEB.userAgent
    val body = okhttp3.RequestBody.create(null, byteArrayOf(0x78, 0))
    val req = Request.Builder().url("$url&rn=0").post(body)
        .header("User-Agent", ua).header("TE", "trailers")
        .header("Range", "bytes=$start-${start.toLong() + length.toLong() - 1}").build()
    return try {
        dlClient.newCall(req).execute().use { r -> "range itag $itag $start+$length (${if (ClientProfiles.streamUserAgent(url) != null) "VISIONOS" else "other"} URL): HTTP ${r.code}" }
    } catch (e: java.io.IOException) {
        "range failed: ${e.javaClass.simpleName}"
    }
}

/** With `--chunk-mb N`, the 20 MB is fetched as sequential N MB ranges (one at a time, as NewPipe pages). */
private var chunkBytes: Long? = null

private val dlClient = OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).callTimeout(120, TimeUnit.SECONDS).build()

/**
 * Downloads the first 20 MB (or the whole file if smaller) of the highest SDR video format with a
 * `range=` URL parameter, as NewPipe does, and compares the rate with the format's bitrate.
 * One request, no retry.
 */
private fun downloadTest(s: ResolvedStreams, resolver: String): String {
    val target = s.video.filter { !it.isHdr && it.url != null }.maxWithOrNull(compareBy({ it.height ?: 0 }, { it.fps ?: 0 }, { it.bitrate ?: 0 }))
        ?: return if (s.isLive) "dl n/a (live, manifest only)" else "dl n/a (no direct URL)"
    val bytes = minOf(DOWNLOAD_BYTES, target.contentLength ?: DOWNLOAD_BYTES)
    val sep = if ('?' in target.url!!) '&' else '?'
    val ua = if (resolver == "android_vr") ClientProfiles.ANDROID_VR.userAgent else ClientProfiles.WEB.userAgent
    val step = chunkBytes ?: bytes
    val start = System.nanoTime()
    var got = 0L
    var requests = 0
    try {
        var from = 0L
        while (from < bytes) {
            val to = minOf(bytes, from + step) - 1
            val req = Request.Builder().url("${target.url}${sep}range=$from-$to").header("User-Agent", ua).build()
            requests++
            dlClient.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return "dl ${target.height}p HTTP ${r.code} on request $requests"
                val buf = ByteArray(64 * 1024)
                r.body!!.byteStream().use { inp -> while (true) { val n = inp.read(buf); if (n < 0) break; got += n } }
            }
            from = to + 1
        }
    } catch (e: java.io.IOException) {
        return "dl ${target.height}p failed: ${e.javaClass.simpleName}"
    }
    val secs = (System.nanoTime() - start) / 1e9
    val rate = got / secs
    val ratio = target.bitrate?.let { rate * 8 / it }
    return "dl ${target.height}p ${target.codec} %.1f MB in %d req, %.1fs = %.1f Mbit/s, format %.1f Mbit/s, %s x".format(
        got / 1e6, requests, secs, rate * 8 / 1e6, (target.bitrate ?: 0) / 1e6, ratio?.let { "%.1f".format(it) } ?: "?")
}
