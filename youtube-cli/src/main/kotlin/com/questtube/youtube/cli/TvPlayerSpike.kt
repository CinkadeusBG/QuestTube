package com.questtube.youtube.cli

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.innertube.InnerTubeException
import com.questtube.youtube.streams.NewPipeResolver
import com.questtube.youtube.streams.PlayerResponseParser
import com.questtube.youtube.streams.StreamException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager

/**
 * `tvplayer VIDEO_ID... [--solve-newpipe] [--download]`: P1-6 spike only. Resolver 3 is built only if
 * D1 says so.
 *
 * Follows yt-dlp `_video.py` (read 17 Dec 2026): the TV client needs an 8-digit signature timestamp
 * (`FORCE_STS_SUFFIX = '001'`) taken from the `tv-player-ias-tcl` variant of the current player, and
 * its URLs are solved against that same script. Player ID from `iframe_api`, as yt-dlp does.
 */
internal fun tvPlayerSpike(args: List<String>): Int {
    val ids = args.filter { !it.startsWith("--") && it.length == 11 }
    val http = OkHttpClient()

    val it = innerTube()
    val info = com.questtube.youtube.history.TvPlayerScript(it).info()
    val sts = info.signatureTimestamp
    println("player ${info.playerId}, sts $sts")

    var failures = 0
    for (id in ids) {
        Thread.sleep(2000)
        val body = buildJsonObject {
            put("videoId", id)
            putJsonObject("playbackContext") {
                putJsonObject("contentPlaybackContext") {
                    put("html5Preference", "HTML5_PREF_WANTS")
                    put("signatureTimestamp", sts)
                }
            }
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val s = try {
            val resp = it.call(ClientProfiles.TV, "player", body)
            if ("--capture" in args) capture("tvplayer-$id.json", resp.raw)
            PlayerResponseParser.parse(id, "tv", resp.json)
        } catch (e: StreamException) { println("$id | tv | ${e.failure}: ${e.message}"); failures++; continue }
        catch (e: InnerTubeException) { println("$id | tv | ${e.message}"); failures++; continue }
        // Highest format that can be fetched at all: SABR-only formats carry neither a URL nor a cipher.
        val top = s.video.filter { !it.isHdr && (it.url != null || it.signatureCipher != null) }.maxByOrNull { (it.height ?: 0) * 1000 + (it.fps ?: 0) }
        println("$id | tv | OK top ${s.highest?.height}p, ${s.video.size}v ${s.audio.size}a | cipher ${s.formats.count { f -> f.needsSignatureSolving }}, direct ${s.formats.count { f -> f.url != null }}, n-param ${s.formats.count { f -> f.hasNParameter }}")
        if ("--solve-newpipe" in args && top != null) println("    " + solveWithNewPipe(id, top, "--download" in args, http))
    }
    return if (failures == 0) 0 else 1
}

/** Tries NewPipe's public solvers (built from the web player) on a TV format, then a 2 MB range. */
private fun solveWithNewPipe(videoId: String, f: com.questtube.youtube.streams.StreamFormat, download: Boolean, http: OkHttpClient): String {
    NewPipeResolver() // makes sure NewPipe is initialised with our serial downloader
    return try {
        val base = f.url ?: run {
            val q = (f.signatureCipher ?: return "itag ${f.itag}: no URL and no cipher").split('&')
                .associate { kv -> kv.substringBefore('=') to java.net.URLDecoder.decode(kv.substringAfter('='), Charsets.UTF_8) }
            val sig = YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, q.getValue("s"))
            "${q.getValue("url")}&${q["sp"] ?: "signature"}=${java.net.URLEncoder.encode(sig, Charsets.UTF_8)}"
        }
        val url = base
        val solved = YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, url)
        if (!download) return "itag ${f.itag}: signature ${if (f.url == null) "solved" else "not needed"}, n changed by NewPipe: ${solved != url}"
        val r = http.newCall(Request.Builder().url("$solved&range=0-2097151").header("User-Agent", ClientProfiles.TV.userAgent).build()).execute()
        val first = r.use { "itag ${f.itag} ${f.height}p: n solved ${solved != url}, 2 MB range HTTP ${it.code}, ${it.body?.bytes()?.size ?: 0} bytes" }
        // P2-3: Android VR URLs are refused past about a minute of media; ask once for the middle of the file.
        val len = f.contentLength ?: return "$first, late n/a (no length)"
        val from = len / 2
        Thread.sleep(1000)
        val late = http.newCall(Request.Builder().url("$solved&range=$from-${from + 1_048_575}").header("User-Agent", ClientProfiles.TV.userAgent).build()).execute()
        late.use { "$first, late range at ${from / 1_000_000} MB HTTP ${it.code}" }
    } catch (e: Exception) {
        "NewPipe solver failed: ${e.javaClass.simpleName}: ${e.message?.take(120)}"
    }
}
