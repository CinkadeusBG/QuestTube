package com.questtube.youtube.innertube

import com.questtube.youtube.ClientProfile
import com.questtube.youtube.ClientProfiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** A failed InnerTube call. Never carries request headers, so it cannot leak a token. */
class InnerTubeException(val endpoint: String, val httpCode: Int?, message: String) : Exception(message)

/** A successful InnerTube response: the parsed tree and the raw text, for captures. */
class InnerTubeResponse(val endpoint: String, val httpCode: Int, val raw: String) {
    val json: JsonObject by lazy { Json.parseToJsonElement(raw).jsonObject }
}

/**
 * The one way `:youtube` talks to InnerTube.
 *
 * Request shape and headers follow yt-dlp `_base.py` (`_extract_context`, `generate_api_headers`),
 * read 2026-12-17. Being a well-behaved client (architecture §4.7):
 * - one request at a time, across all profiles;
 * - no retries at all here: a 4xx or 5xx is thrown to the caller, who decides;
 * - signed-out profiles reuse one visitor ID, learned on first contact.
 *
 * @param accessToken supplies a fresh token for signed-in profiles. Null when no one is signed in.
 */
class InnerTube(
    private val http: OkHttpClient = OkHttpClient(),
    private val accessToken: (() -> String)? = null,
    private val visitor: VisitorStore = InMemoryVisitorStore(),
    private val baseUrl: String = "https://www.youtube.com/youtubei/v1/",
) {
    private val lock = Any()

    /**
     * POSTs `{context, ...body}` to [endpoint] (for example `browse`, `next`, `account/accounts_list`).
     * Fields in [body] sit beside `context` at the top level.
     */
    fun call(profile: ClientProfile, endpoint: String, body: JsonObject = JsonObject(emptyMap())): InnerTubeResponse =
        synchronized(lock) { send(profile, endpoint, body) }

    /**
     * A plain signed-out GET outside InnerTube (search suggestions). Same rules: one at a time,
     * no retries, [profile]'s user agent, English.
     */
    fun getText(profile: ClientProfile, url: String): String = synchronized(lock) {
        val req = Request.Builder().url(url)
            .header("User-Agent", profile.userAgent)
            .header("Accept-Language", ClientProfiles.LANGUAGE)
            .get().build()
        val name = url.substringAfter("://").substringBefore('?')
        try {
            http.newCall(req).execute().use {
                if (!it.isSuccessful) throw InnerTubeException(name, it.code, "$name failed with HTTP ${it.code}")
                it.body?.string().orEmpty()
            }
        } catch (e: java.io.IOException) {
            throw InnerTubeException(name, null, "$name network error: ${e.javaClass.simpleName}")
        }
    }

    /**
     * A GET to a URL YouTube handed back, such as a playback-tracking URL, with [profile]'s user agent and,
     * for a signed-in profile, its token. One at a time, never retried. Returns the HTTP status.
     */
    fun ping(profile: ClientProfile, url: String): Int = synchronized(lock) {
        val name = url.substringAfter("://").substringBefore('?')
        val token = if (profile.signedIn) {
            (accessToken ?: throw InnerTubeException(name, null, "${profile.key} needs sign-in and no one is signed in"))()
        } else null
        val req = Request.Builder().url(url)
            .header("User-Agent", profile.userAgent)
            .header("Accept-Language", ClientProfiles.LANGUAGE)
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .get().build()
        try {
            http.newCall(req).execute().use {
                if (!it.isSuccessful) throw InnerTubeException(name, it.code, "$name failed with HTTP ${it.code}")
                it.code
            }
        } catch (e: java.io.IOException) {
            throw InnerTubeException(name, null, "$name network error: ${e.javaClass.simpleName}")
        }
    }

    /** Whether a visitor ID is stored for signed-out requests. */
    fun hasVisitorId(): Boolean = visitor.load() != null

    private fun send(profile: ClientProfile, endpoint: String, body: JsonObject): InnerTubeResponse {
        val token = if (profile.signedIn) {
            (accessToken ?: throw InnerTubeException(endpoint, null, "${profile.key} needs sign-in and no one is signed in"))()
        } else null
        val visitorId = if (profile.signedIn) null else visitor.load()

        val payload = buildJsonObject {
            put("context", context(profile, visitorId))
            body.forEach { (k, v) -> if (k != "context") put(k, v) }
        }
        val req = Request.Builder()
            .url("$baseUrl$endpoint?prettyPrint=false&alt=json")
            .header("User-Agent", profile.userAgent)
            .header("X-YouTube-Client-Name", profile.nameId.toString())
            .header("X-YouTube-Client-Version", profile.version)
            .header("Origin", "https://www.youtube.com")
            .header("Accept-Language", ClientProfiles.LANGUAGE)
            .apply {
                if (token != null) header("Authorization", "Bearer $token")
                if (visitorId != null) header("X-Goog-Visitor-Id", visitorId)
            }
            .post(payload.toString().toRequestBody(JSON))
            .build()

        val (code, raw) = try {
            http.newCall(req).execute().use { it.code to (it.body?.string().orEmpty()) }
        } catch (e: java.io.IOException) {
            throw InnerTubeException(endpoint, null, "$endpoint (${profile.key}) network error: ${e.javaClass.simpleName}")
        }
        if (code !in 200..299) {
            throw InnerTubeException(endpoint, code, "$endpoint (${profile.key}) failed with HTTP $code${errorReason(raw)}")
        }
        val response = InnerTubeResponse(endpoint, code, raw)
        if (!profile.signedIn && visitorId == null) {
            runCatching { visitorDataOf(response.json) }.getOrNull()?.let(visitor::save)
        }
        return response
    }

    companion object {
        private val JSON = "application/json".toMediaType()

        /** `context.client` for [profile]. English, US, UTC, as LNG-1 and yt-dlp's `_extract_context` do. */
        fun context(profile: ClientProfile, visitorId: String? = null): JsonObject = buildJsonObject {
            putJsonObject("client") {
                put("clientName", profile.name)
                put("clientVersion", profile.version)
                put("userAgent", profile.userAgent)
                put("hl", ClientProfiles.LANGUAGE)
                put("gl", ClientProfiles.REGION)
                put("timeZone", "UTC")
                put("utcOffsetMinutes", 0)
                profile.contextExtras.forEach { (k, v) ->
                    when (v) {
                        is Number -> put(k, v)
                        is Boolean -> put(k, v)
                        else -> put(k, v.toString())
                    }
                }
                if (visitorId != null) put("visitorData", visitorId)
            }
        }

        fun visitorDataOf(root: JsonObject): String? =
            ((root["responseContext"] as? JsonObject)?.get("visitorData") as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

        /** InnerTube error bodies carry `error.status` and `error.message`. Neither holds account data. */
        private fun errorReason(raw: String): String = runCatching {
            val err = Json.parseToJsonElement(raw).jsonObject["error"] as JsonObject
            val status = (err["status"] as? JsonPrimitive)?.content
            val msg = (err["message"] as? JsonPrimitive)?.content
            listOfNotNull(status, msg).joinToString(": ").let { if (it.isEmpty()) "" else " ($it)" }
        }.getOrDefault("")
    }
}

/** Where the signed-out visitor ID is kept between runs. */
interface VisitorStore {
    fun load(): String?
    fun save(id: String)
    fun clear()
}

class InMemoryVisitorStore : VisitorStore {
    @Volatile private var id: String? = null
    override fun load() = id
    override fun save(id: String) { this.id = id }
    override fun clear() { id = null }
}

/** Visitor ID file beside the tokens, `.questtube/visitor.json` under the home folder by default. */
class FileVisitorStore(
    private val file: java.io.File = com.questtube.youtube.auth.FileTokenStore.defaultDir().resolve("visitor.json"),
) : VisitorStore {
    override fun load(): String? = runCatching {
        (Json.parseToJsonElement(file.readText()).jsonObject["visitorData"] as JsonPrimitive).content
    }.getOrNull()

    override fun save(id: String) {
        file.parentFile.mkdirs()
        file.writeText(buildJsonObject { put("visitorData", id) }.toString())
    }

    override fun clear() { file.delete() }
}

/** Small tree helpers for parsers: tolerant of missing fields (architecture §4.4). */
object JsonTree {
    /** Text from a plain string, `{simpleText}` or `{runs:[{text}]}`. */
    fun text(e: JsonElement?): String? = when (e) {
        is JsonPrimitive -> e.content
        is JsonObject -> (e["simpleText"] as? JsonPrimitive)?.content
            ?: (e["runs"] as? kotlinx.serialization.json.JsonArray)?.joinToString("") {
                ((it as? JsonObject)?.get("text") as? JsonPrimitive)?.content.orEmpty()
            }
        else -> null
    }

    /** Every object anywhere under [root], depth first. */
    fun objects(root: JsonElement): Sequence<JsonObject> = sequence {
        val stack = ArrayDeque<JsonElement>().apply { add(root) }
        while (stack.isNotEmpty()) {
            when (val e = stack.removeLast()) {
                is JsonObject -> { yield(e); e.values.reversed().forEach(stack::addLast) }
                is kotlinx.serialization.json.JsonArray -> e.reversed().forEach(stack::addLast)
                else -> {}
            }
        }
    }
}
