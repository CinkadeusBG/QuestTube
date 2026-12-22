package com.questtube.youtube.cli

import com.questtube.dlna.ContentDirectory
import com.questtube.dlna.DlnaClient
import com.questtube.dlna.DlnaItem
import com.questtube.dlna.MediaServer
import com.questtube.dlna.Resource

/**
 * Bench commands for the :dlna module (P10-0). All read-only: a search on the local network, `Browse`
 * requests, and one-byte requests for a file. Nothing here goes to YouTube.
 *
 * The output holds the server's own library titles. It is for the terminal, never for a committed file.
 */
internal fun dlnaCommand(args: List<String>): Int {
    val words = args.filterNot { it.startsWith("--") }.toMutableList()
    // A flag's value is the word after it.
    fun flag(name: String): String? = args.indexOf(name).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }?.also { words.remove(it) }
    val host = flag("--host")
    val wait = flag("--wait")?.toLongOrNull() ?: 3000
    val start = flag("--start")?.toIntOrNull() ?: 0
    val count = flag("--count")?.toIntOrNull() ?: DlnaClient.PAGE
    val verbose = "--verbose" in args
    val client = DlnaClient(log = { if (verbose) println("  [dlna] $it") })

    return when (words.firstOrNull()) {
        "scan" -> {
            // With an address: that machine alone, and a Jellyfin there is also asked over HTTP.
            val servers = if (host != null) listOfNotNull(client.findAt(host, wait.coerceAtMost(1500))) else client.discover(wait)
            if (servers.isEmpty()) {
                println("no media server answered" + if (host == null) " the search. Try: dlna scan --host ADDRESS" else " at that address")
                return 1
            }
            println("${servers.size} media server(s):")
            for (s in servers) {
                println("  ${s.name}  (${listOfNotNull(s.manufacturer, s.model).joinToString(", ").ifEmpty { "no model named" }})")
                println("    ${s.udn}")
                println("    description: ${s.location}")
                println("    browse at:   ${s.contentDirectoryUrl}  (${s.contentDirectoryType.substringAfterLast(":service:")})")
            }
            0
        }
        "browse" -> {
            val server = serverFor(client, words.getOrNull(1), wait) ?: return 1
            val objectId = words.getOrNull(2) ?: ContentDirectory.ROOT
            if ("--capture" in args) {
                capture("dlna-browse-${safeName(objectId)}-$start.xml", client.browseRaw(server, objectId, start, count))
            }
            val page = client.browse(server, objectId, start, count)
            println("${server.name}: ${page.returned} entr${if (page.returned == 1) "y" else "ies"} from $start" +
                (page.total?.let { " of $it" } ?: "") + if (page.skipped > 0) ", ${page.skipped} not folders or videos" else "")
            for (item in page.items) when (item) {
                is DlnaItem.Folder -> println("  [folder] ${item.id}  ${item.title}" + (item.childCount?.let { "  ($it inside)" } ?: ""))
                is DlnaItem.Video -> {
                    println("  [video]  ${item.id}  ${item.title}")
                    for (r in item.resources) println("           ${if (r == item.primary) "*" else " "} ${describe(r)}")
                }
            }
            0
        }
        "probe" -> {
            val server = serverFor(client, words.getOrNull(1), wait) ?: return 1
            val objectId = words.getOrNull(2) ?: run { System.err.println("usage: dlna probe SERVER OBJECT_ID"); return 2 }
            val video = client.item(server, objectId) as? DlnaItem.Video ?: run { println("that entry is not a video"); return 1 }
            println(video.title)
            var ok = true
            // One request per way the server offers the file, one after another.
            for (r in video.resources) {
                println("  ${if (r == video.primary) "*" else " "} ${describe(r)}")
                println("      ${r.url.substringBefore('?')}")
                val p = client.probe(r.url)
                println("      HTTP ${p.httpCode}, ${p.contentType ?: "no type"}, ${p.length?.let(::size) ?: "length not given"}, " +
                    if (p.ranges) "byte ranges honoured (seekable)" else "byte ranges NOT honoured")
                if (r == video.primary && p.httpCode !in 200..299) ok = false
            }
            if (ok) 0 else 1
        }
        else -> {
            System.err.println("usage: dlna scan [--host ADDRESS] | dlna browse SERVER [OBJECT_ID] [--start N] [--count N] [--capture] | dlna probe SERVER OBJECT_ID")
            2
        }
    }
}

/** [name] is a description address (`http://…`) or a host to ask directly. */
private fun serverFor(client: DlnaClient, name: String?, waitMs: Long): MediaServer? {
    if (name == null) {
        System.err.println("name the server: its address, or its description's http:// address from `dlna scan`")
        return null
    }
    if (name.startsWith("http://") || name.startsWith("https://")) {
        return client.describe(name) ?: run { println("that device is not a media server"); null }
    }
    return client.findAt(name, waitMs.coerceAtMost(1500)) ?: run { println("no media server answered at that address"); null }
}

private fun describe(r: Resource): String = listOfNotNull(
    r.mime ?: "type not given",
    if (r.width != null && r.height != null) "${r.width}x${r.height}" else null,
    r.durationMs?.let(::clock),
    r.sizeBytes?.let(::size),
    r.bitrate?.let { "%.1f Mbit/s".format(it * 8 / 1_000_000.0) },
    if (r.transcoded) "transcoded by the server" else "the file as it is",
    when (r.byteSeek) { true -> "says seekable"; false -> "says not seekable by bytes"; null -> null },
).joinToString(", ")

private fun clock(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

private fun size(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.2f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.0f MB".format(bytes / (1L shl 20).toDouble())
    else -> "$bytes bytes"
}

private fun safeName(id: String): String = id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(60)
