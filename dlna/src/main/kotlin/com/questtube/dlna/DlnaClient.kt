package com.questtube.dlna

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** What a one-byte request for a file showed: whether it is there and whether it can be seeked. */
data class ResourceProbe(
    val httpCode: Int,
    val contentType: String?,
    /** The file's whole length: from `Content-Range` when the server honoured the range, else `Content-Length`. */
    val length: Long?,
    /** True when the server answered 206, so a player can jump about in the file. */
    val ranges: Boolean,
)

/**
 * Media servers on the local network: find them, list their folders, and get a file's address. Every call
 * blocks, so call it off the main thread. Nothing is cached and nothing repeats by itself.
 *
 * [log] gets one line per request: what was asked and how it went, without titles or addresses' queries.
 */
class DlnaClient(
    http: OkHttpClient = OkHttpClient(),
    private val log: (String) -> Unit = {},
) {
    // A server on the LAN answers at once or not at all.
    private val http: OkHttpClient = http.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * The media servers that answer a search within [waitMs]. With a [host], asks that one machine, which
     * works where multicast is blocked. Anything that answers but is not a media server is left out.
     */
    fun discover(waitMs: Long = 3000, host: String? = null, port: Int = Ssdp.PORT): List<MediaServer> {
        val replies = Ssdp.search(waitMs = waitMs, host = host, port = port, log = log)
        val servers = LinkedHashMap<String, MediaServer>()
        for (reply in replies) {
            val server = try {
                describe(reply.location)
            } catch (e: Exception) {
                // Our own exception's words hold no address or content; another's might.
                log("a description could not be read: ${(e as? DlnaException)?.message ?: e.javaClass.simpleName}")
                null
            } ?: continue
            servers.putIfAbsent(server.udn, server)
        }
        return servers.values.toList()
    }

    /**
     * The media server on one machine whose address is known, for when the search finds nothing: a guest
     * network, or a server in a container that multicast does not reach.
     *
     * First that machine is asked directly, as [discover] does. If it stays silent, one more thing is
     * tried: a Jellyfin server says who it is without a login at `/System/Info/Public`, and its DLNA
     * plugin serves the description at `/Dlna/<that id>/description.xml` (routes read from the plugin's
     * source, 21 Dec 2026; **not yet seen working**: the owner's server had no DLNA plugin that day).
     */
    fun findAt(host: String, waitMs: Long = 1500, jellyfinPort: Int = 8096, ssdpPort: Int = Ssdp.PORT): MediaServer? {
        discover(waitMs, host, ssdpPort).firstOrNull()?.let { return it }
        val base = "http://$host:$jellyfinPort"
        val id = try {
            JELLYFIN_ID.find(get("$base/System/Info/Public", "jellyfin info"))?.groupValues?.get(1)
        } catch (e: DlnaException) {
            null
        } ?: return null
        log("a Jellyfin server answers there: asking for its DLNA description")
        return try {
            describe("$base/Dlna/$id/description.xml")
        } catch (e: DlnaException) {
            // 404 here is a Jellyfin without its DLNA plugin.
            log("no DLNA description: ${e.message}")
            null
        }
    }

    /** The media server whose description is at [location], or null when that device is not one. */
    fun describe(location: String): MediaServer? = DeviceDescription.parse(get(location, "description"), location)

    /** The entries inside [objectId] on [server], [count] of them from [start]. */
    fun browse(server: MediaServer, objectId: String = ContentDirectory.ROOT, start: Int = 0, count: Int = PAGE): BrowsePage =
        ContentDirectory.parseBrowseResponse(browseRaw(server, objectId, start, count), log)

    /** The one entry [objectId] itself, or null when it is neither a folder nor a video. */
    fun item(server: MediaServer, objectId: String): DlnaItem? =
        ContentDirectory.parseBrowseResponse(browseRaw(server, objectId, 0, 1, children = false), log).items.firstOrNull()

    /** A `Browse` answer as the server sent it. It holds the library's titles: for `captures/` only. */
    fun browseRaw(server: MediaServer, objectId: String, start: Int, count: Int, children: Boolean = true): String {
        val body = ContentDirectory.browseRequest(server.contentDirectoryType, objectId, start, count, children)
        val request = Request.Builder().url(server.contentDirectoryUrl)
            .header("SOAPACTION", ContentDirectory.browseAction(server.contentDirectoryType))
            .post(body.toRequestBody(SOAP))
            .build()
        return call(request, "browse") { code, text ->
            // A refusal comes as HTTP 500 with a SOAP fault inside, which the parser turns into words.
            if (code !in 200..299 && !text.contains("Fault")) throw DlnaException("browse failed: HTTP $code")
            text
        }
    }

    /** Asks for the first byte of [url]: is the file there, and does the server honour byte ranges. */
    fun probe(url: String): ResourceProbe {
        val request = Request.Builder().url(url).header("Range", "bytes=0-0").build()
        try {
            http.newCall(request).execute().use { r ->
                val total = r.header("Content-Range")?.substringAfter('/', "")?.toLongOrNull()
                val probe = ResourceProbe(
                    httpCode = r.code,
                    contentType = r.header("Content-Type"),
                    length = total ?: r.header("Content-Length")?.toLongOrNull()?.takeIf { r.code != 206 },
                    ranges = r.code == 206,
                )
                log("probe: HTTP ${probe.httpCode}")
                return probe
            }
        } catch (e: IOException) {
            throw DlnaException("the file's address did not answer (${e.javaClass.simpleName})", e)
        }
    }

    private fun get(url: String, what: String): String =
        call(Request.Builder().url(url).build(), what) { code, text ->
            if (code !in 200..299) throw DlnaException("$what failed: HTTP $code")
            text
        }

    private fun <T> call(request: Request, what: String, read: (Int, String) -> T): T {
        try {
            http.newCall(request).execute().use { r ->
                val text = r.body?.string().orEmpty()
                log("$what: HTTP ${r.code}, ${text.length} characters")
                return read(r.code, text)
            }
        } catch (e: IOException) {
            throw DlnaException("$what: the server did not answer (${e.javaClass.simpleName})", e)
        } catch (e: IllegalArgumentException) {
            throw DlnaException("$what: not an address that can be asked", e)
        }
    }

    companion object {
        /** Entries asked for at a time. */
        const val PAGE = 50
        private val SOAP = "text/xml; charset=\"utf-8\"".toMediaType()
        private val JELLYFIN_ID = Regex("\"Id\"\\s*:\\s*\"([0-9a-fA-F-]{32,36})\"")
    }
}
