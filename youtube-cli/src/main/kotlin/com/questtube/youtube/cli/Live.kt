package com.questtube.youtube.cli

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.streams.AndroidVrResolver
import com.questtube.youtube.streams.HlsPlaylistParser
import com.questtube.youtube.streams.NewPipeResolver
import com.questtube.youtube.streams.StreamException
import com.questtube.youtube.streams.StreamResolver
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private val liveClient = OkHttpClient.Builder().readTimeout(20, TimeUnit.SECONDS).callTimeout(60, TimeUnit.SECONDS).build()

/**
 * `live VIDEO_ID [--resolver android_vr|newpipe|both]`
 *
 * P1-7. Resolves a live video to its HLS manifest, downloads the master playlist and lists its variants,
 * then reads the top variant's media playlist and times one segment. Four GETs per resolver, in order,
 * none retried. Also counts the DASH manifest's representations when the resolver gives one.
 */
internal fun liveCommand(args: List<String>): Int = runBlocking {
    val id = args.firstOrNull { !it.startsWith("--") && it.length == 11 }
        ?: run { System.err.println("live needs an 11-character video ID"); return@runBlocking 2 }
    val which = args.indexOf("--resolver").takeIf { it >= 0 }?.let { args.getOrNull(it + 1) } ?: "android_vr"
    val resolvers = buildList<StreamResolver> {
        if (which == "android_vr" || which == "both") add(AndroidVrResolver(innerTube()))
        if (which == "newpipe" || which == "both") add(NewPipeResolver())
    }
    var failures = 0
    for (r in resolvers) {
        val ua = if (r.name == "android_vr") ClientProfiles.ANDROID_VR.userAgent else ClientProfiles.WEB.userAgent
        try {
            val s = r.resolve(id)
            println("$id | ${r.name} | live=${s.isLive} | HLS ${if (s.hlsManifestUrl != null) "yes" else "no"} | DASH ${if (s.dashManifestUrl != null) "yes" else "no"}")
            val hls = s.hlsManifestUrl
            if (!s.isLive || hls == null) { println("  FAIL: no live HLS manifest"); failures++; continue }
            val masterText = get(hls, ua)
            if (!HlsPlaylistParser.isMaster(masterText)) { println("  FAIL: manifest is not a master playlist"); failures++; continue }
            val variants = HlsPlaylistParser.master(masterText, hls)
            println("  master playlist: ${variants.size} variants")
            variants.sortedBy { it.bandwidth ?: 0 }.forEach {
                println("    ${it.width}x${it.height}@${it.fps} ${it.bandwidth?.let { b -> "%.1f Mbit/s".format(b / 1e6) }} ${it.codecs}")
            }
            val top = variants.maxByOrNull { it.bandwidth ?: 0 }
            if (top == null) { println("  FAIL: no variants"); failures++; continue }
            Thread.sleep(500)
            val media = HlsPlaylistParser.media(get(top.uri, ua), top.uri)
            println("  top variant playlist: ${media.segmentUris.size} segments, target ${media.targetDurationSeconds}s, sequence ${media.mediaSequence}, ${if (media.ended) "ENDED" else "still live"}")
            val seg = media.segmentUris.lastOrNull()
            if (seg == null) { println("  FAIL: no segments"); failures++; continue }
            Thread.sleep(500)
            val t0 = System.nanoTime()
            val bytes = getBytes(seg, ua)
            val secs = (System.nanoTime() - t0) / 1e9
            println("  newest segment: ${bytes / 1024} KB in ${"%.2f".format(secs)} s (${"%.1f".format(bytes * 8 / secs / 1e6)} Mbit/s)")
            s.dashManifestUrl?.let { dash ->
                Thread.sleep(500)
                val reps = Regex("<Representation ").findAll(get(dash, ua)).count()
                println("  DASH manifest: $reps representations")
            }
        } catch (e: StreamException) {
            println("$id | ${r.name} | ${e.failure}: ${e.message?.take(160)}"); failures++
        } catch (e: java.io.IOException) {
            println("$id | ${r.name} | FAIL: ${e.message?.take(160)}"); failures++
        }
        Thread.sleep(2000)
    }
    if (failures == 0) 0 else 1
}

private fun request(url: String, ua: String) = Request.Builder().url(url).header("User-Agent", ua).build()

private fun get(url: String, ua: String): String = liveClient.newCall(request(url, ua)).execute().use {
    if (!it.isSuccessful) throw java.io.IOException("HTTP ${it.code} on ${url.substringBefore('?').take(60)}")
    it.body!!.string()
}

private fun getBytes(url: String, ua: String): Long = liveClient.newCall(request(url, ua)).execute().use {
    if (!it.isSuccessful) throw java.io.IOException("HTTP ${it.code} on segment")
    it.body!!.source().let { src -> var n = 0L; val buf = okio.Buffer(); while (true) { val r = src.read(buf, 65536); if (r < 0) break; n += r; buf.clear() }; n }
}
