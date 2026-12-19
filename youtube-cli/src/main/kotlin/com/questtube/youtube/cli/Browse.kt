package com.questtube.youtube.cli

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.innertube.InnerTubeException
import com.questtube.youtube.innertube.JsonTree
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** YouTube's own channel. Public, stable, and has tabs with labels to check the language on. */
private const val PUBLIC_CHANNEL = "UCBR8-60-B28hp2BmDPdntcQ"
private const val HOME = "FEwhat_to_watch"

/** Words any English browse page carries in its labels. Used to check LNG-1, not to parse. */
private val ENGLISH_MARKERS = listOf("Home", "Videos", "Subscribe", "subscribers", "views", "ago", "Playlists", "Shorts", "Live")

/**
 * Raw `browse` call, one per profile. Prints the HTTP status, whether the call was signed in,
 * and a sample of labels so the language can be checked. With `--profile all` it makes three
 * calls in sequence, never in parallel.
 */
internal fun browse(args: List<String>): Int {
    fun opt(name: String) = args.indexOf(name).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }
    val profileArg = opt("--profile") ?: "all"
    val profiles = if (profileArg == "all") ClientProfiles.all
        else listOf(ClientProfiles.byKey(profileArg) ?: run { System.err.println("unknown profile"); return 2 })
    val it = innerTube()
    var failures = 0
    for (p in profiles) {
        val id = opt("--id") ?: if (p.signedIn) HOME else PUBLIC_CHANNEL
        print("${p.key.padEnd(11)} browse $id: ")
        try {
            val r = it.call(p, "browse", buildJsonObject { put("browseId", id) })
            val root = r.json
            val labels = labels(root)
            val markers = ENGLISH_MARKERS.filter { m -> labels.any { l -> l.contains(m) } }
            println("HTTP ${r.httpCode}, ${r.raw.length} chars, logged_in=${loggedIn(root) ?: "?"}")
            println("            labels: ${labels.take(12).joinToString(" | ")}")
            println("            english markers: ${if (markers.isEmpty()) "NONE" else markers.joinToString(", ")}")
            if (markers.isEmpty()) failures++
            if ("--capture" in args) capture("browse-${p.key}-$id.json", r.raw)
        } catch (e: InnerTubeException) {
            println("FAILED, ${e.message}")
            failures++
        }
    }
    return if (failures == 0) 0 else 1
}

/** Short display strings, in document order, without repeats. */
private fun labels(root: JsonObject): List<String> =
    JsonTree.objects(root)
        .flatMap { o -> listOfNotNull(o["title"], o["text"], o["label"], o["content"]).asSequence() }
        .mapNotNull { e -> (if (e is JsonObject || e is JsonPrimitive) JsonTree.text(e) else null)?.trim() }
        .filter { s -> s.length in 2..40 && s.any(Char::isLetter) && !s.startsWith("http") }
        .distinct()
        .toList()

/** `responseContext.serviceTrackingParams[].params[]` carries `logged_in` as "0" or "1". */
private fun loggedIn(root: JsonObject): String? =
    ((root["responseContext"] as? JsonObject)?.get("serviceTrackingParams") as? JsonArray)
        ?.asSequence()
        ?.flatMap { ((it as? JsonObject)?.get("params") as? JsonArray).orEmpty().asSequence() }
        ?.mapNotNull { it as? JsonObject }
        ?.firstOrNull { (it["key"] as? JsonPrimitive)?.content == "logged_in" }
        ?.let { (it["value"] as? JsonPrimitive)?.content }

/**
 * `raw ENDPOINT [key=value ...] [--profile P]`: one call, body fields from the pairs, response saved
 * under `captures/`. For reading response shapes before a parser exists. Read-only endpoints only:
 * write endpoints are refused here and go through the guarded commands.
 */
internal fun raw(args: List<String>): Int {
    val endpoint = args.firstOrNull { !it.startsWith("--") && "=" !in it } ?: run { System.err.println("raw needs an endpoint"); return 2 }
    // reel/*: the Shorts sequence (issue #25), read-only, as YouTube.js and SmartTube send it.
    if (endpoint !in setOf("browse", "next", "player", "search", "music/get_search_suggestions", "navigation/resolve_url",
            "reel/reel_item_watch", "reel/reel_watch_sequence")) {
        System.err.println("raw only calls read-only endpoints"); return 2
    }
    val profileKey = args.indexOf("--profile").takeIf { it >= 0 }?.let { args.getOrNull(it + 1) } ?: "tv"
    val profile = ClientProfiles.byKey(profileKey) ?: run { System.err.println("unknown profile"); return 2 }
    // A value that is JSON (true, 3, {...}) goes as JSON; anything else as a string.
    val body = buildJsonObject {
        args.filter { "=" in it && !it.startsWith("--") }.forEach { kv ->
            val v = kv.substringAfter('=')
            val json = if (v == "true" || v == "false" || v.startsWith("{") || v.toLongOrNull() != null)
                runCatching { kotlinx.serialization.json.Json.parseToJsonElement(v) }.getOrNull() else null
            if (json != null) put(kv.substringBefore('='), json) else put(kv.substringBefore('='), v)
        }
    }
    return try {
        val r = innerTube().call(profile, endpoint, body)
        println("${profile.key} $endpoint: HTTP ${r.httpCode}, ${r.raw.length} chars")
        capture("raw-${profile.key}-${endpoint.replace('/', '_')}-${body.values.joinToString("_") { it.toString().trim('"').take(16) }}.json", r.raw)
        0
    } catch (e: InnerTubeException) {
        println("FAILED, ${e.message}"); 1
    }
}
