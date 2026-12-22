package com.questtube.lan

import com.questtube.dlna.BrowsePage
import com.questtube.dlna.ContentDirectory
import com.questtube.dlna.DlnaClient
import com.questtube.dlna.DlnaException
import com.questtube.dlna.DlnaItem
import com.questtube.dlna.MediaServer
import com.questtube.state.LanKeys
import com.questtube.state.LanVideo
import com.questtube.state.Page
import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.FeedPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** What the library asks of the network. [DlnaClient] in the app; a stand-in in tests. Every call blocks. */
interface LanSource {
    fun discover(): List<MediaServer>
    fun findAt(host: String): MediaServer?
    fun describe(location: String): MediaServer?
    fun browse(server: MediaServer, objectId: String, start: Int, count: Int): BrowsePage
}

/** The real thing: `:dlna`'s client. */
class DlnaSource(private val client: DlnaClient) : LanSource {
    override fun discover() = client.discover()
    override fun findAt(host: String) = client.findAt(host)
    override fun describe(location: String) = client.describe(location)
    override fun browse(server: MediaServer, objectId: String, start: Int, count: Int) = client.browse(server, objectId, start, count)
}

/** A media server as the Network page lists it. [online] is null until it has been asked in this run of the app. */
data class LanServer(val id: String, val name: String, val detail: String?, val location: String, val online: Boolean?)

/** The Network page's state. [notice] is one line about the last thing that went wrong, in words for the screen. */
data class LanServers(
    val servers: List<LanServer> = emptyList(),
    val scanning: Boolean = false,
    /** A scan has finished in this run of the app. */
    val scanned: Boolean = false,
    val adding: Boolean = false,
    val notice: String? = null,
)

/** What a tile on a folder page stands for. */
sealed interface LanEntry {
    data class Folder(val page: Page.NetworkFolder) : LanEntry
    data class Video(val video: LanVideo) : LanEntry
}

/**
 * The media servers on the local network, for the Network pages (Phase 10, `planning/08-dlna.md`).
 *
 * A scan runs when asked and at most once by itself, when the Network page first opens. It is three small
 * messages; after it, each remembered server that stayed silent is asked once at its own address. Nothing
 * polls and nothing is retried. Servers seen are remembered in [load]/[save], so they are listed at once
 * next time, greyed until they answer.
 *
 * No Android here, so it is tested on the PC. [multicast] wraps the search in whatever the platform needs
 * to hear its answers (Android's Wi-Fi lock). [log] never gets a title or an address.
 */
class LanLibrary(
    private val scope: CoroutineScope,
    private val source: LanSource,
    private val load: () -> String?,
    private val save: (String) -> Unit,
    private val multicast: (() -> List<MediaServer>) -> List<MediaServer> = { it() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val log: (String) -> Unit = {},
) {
    private val _state = MutableStateFlow(LanServers())
    val state: StateFlow<LanServers> = _state

    /** The servers that have answered in this run, by id: what a folder page needs to ask one. */
    private val live = ConcurrentHashMap<String, MediaServer>()
    /** What each tile handed to a grid stands for, by the tile's id. */
    private val entries = ConcurrentHashMap<String, LanEntry>()
    private var job: Job? = null
    private var loaded = false

    /** The Network page is on show: list what is remembered, and scan if no scan has run yet. */
    fun open() {
        remembered()
        if (!_state.value.scanned && job?.isActive != true) scan()
    }

    private fun remembered() {
        if (loaded) return
        loaded = true
        val known = ServerBook.decode(load())
        if (known.isNotEmpty()) _state.value = _state.value.copy(servers = known.map { LanServer(it.id, it.name, it.detail, it.location, online = null) })
    }

    /** Searches the network once. Does nothing while a search or an add is running. */
    fun scan() {
        remembered()
        if (job?.isActive == true) return
        _state.value = _state.value.copy(scanning = true, notice = null)
        job = scope.launch {
            val before = _state.value.servers
            val merged = try {
                withContext(io) {
                    val found = multicast { source.discover() }
                    val byId = LinkedHashMap<String, MediaServer>()
                    found.forEach { byId[it.udn] = it }
                    // A remembered server the search did not reach (another network segment, a container on
                    // bridge networking) may still answer at its own address. One request each.
                    for (s in before) {
                        if (s.id in byId) continue
                        val again = try { source.describe(s.location) } catch (e: DlnaException) { null }
                        if (again != null && again.udn == s.id) byId[s.id] = again
                    }
                    log("scan: ${found.size} answered the search, ${byId.size - found.size} more at their own address, ${before.size} remembered")
                    byId
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("scan failed: ${e.javaClass.simpleName}")
                _state.value = _state.value.copy(scanning = false, scanned = true, notice = "The search could not run. Is the headset on Wi-Fi?")
                return@launch
            }
            live.putAll(merged)
            // Found servers first, in the order they answered; then the remembered ones that stayed silent.
            val online = merged.values.map { it.listed(online = true) }
            val silent = before.filter { it.id !in merged }.map { it.copy(online = false) }
            for (s in silent) live.remove(s.id)
            publish(online + silent, scanning = false, scanned = true, notice = null)
        }
    }

    /**
     * "Add by address": [text] is a machine's address ("192.168.1.10") or the address of a server's
     * description ("http://…"). The server found is remembered like any other.
     */
    fun add(text: String) {
        remembered()
        val address = text.trim()
        if (address.isEmpty() || job?.isActive == true) return
        _state.value = _state.value.copy(adding = true, notice = null)
        job = scope.launch {
            val server = try {
                withContext(io) {
                    if (address.startsWith("http://") || address.startsWith("https://")) source.describe(address)
                    else source.findAt(address.substringBefore('/').substringBefore(' '))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("add failed: ${e.javaClass.simpleName}")
                null
            }
            if (server == null) {
                log("add: no media server there")
                _state.value = _state.value.copy(adding = false, notice = "No media server answered at that address.")
                return@launch
            }
            live[server.udn] = server
            val rest = _state.value.servers.filterNot { it.id == server.udn }
            log("add: a media server answered")
            publish(listOf(server.listed(online = true)) + rest, adding = false, notice = null)
        }
    }

    /** Takes a server off the list and out of what is remembered. A later scan lists it again if it answers. */
    fun forget(id: String) {
        live.remove(id)
        publish(_state.value.servers.filterNot { it.id == id })
        log("a server was forgotten")
    }

    private fun publish(servers: List<LanServer>, scanning: Boolean = _state.value.scanning, scanned: Boolean = _state.value.scanned,
                        adding: Boolean = _state.value.adding, notice: String? = _state.value.notice) {
        _state.value = LanServers(servers, scanning, scanned, adding, notice)
        save(ServerBook.encode(servers.take(ServerBook.MAX).map { ServerBook.Entry(it.id, it.location, it.name, it.detail) }))
    }

    /** The page for a server's top folder. */
    fun root(server: LanServer) = Page.NetworkFolder(server.id, ContentDirectory.ROOT, server.name)

    /**
     * One page of a folder, as tiles: [continuation] is where the last page ended. Every tile handed out is
     * kept in [entry], so a press on it can be told apart: a folder to open or a file to play.
     */
    suspend fun page(folder: Page.NetworkFolder, continuation: String?): FeedPage = withContext(io) {
        val server = live[folder.serverId] ?: throw DlnaException("that server has not answered yet")
        val start = continuation?.toIntOrNull() ?: 0
        val page = source.browse(server, folder.folderId, start, PAGE)
        // Subfolders that do not say how many entries they hold (or say 0, which Jellyfin also writes for
        // "not counted") are asked, one small request each, when the page has only a few of them. With many,
        // none is asked and their tiles say "Folder".
        val uncounted = page.items.filterIsInstance<DlnaItem.Folder>().filter { LanTiles.stated(it) == null }
        val asked = if (uncounted.size <= COUNT_CHECKS) uncounted.associate { it.id to counted(server, it.id) } else emptyMap()
        val items = ArrayList<FeedItem>()
        var videos = 0
        for (item in page.items) {
            val key = LanKeys.of(server.udn, item.id)
            when (item) {
                is DlnaItem.Folder -> {
                    entries[key] = LanEntry.Folder(Page.NetworkFolder(server.udn, item.id, item.title))
                    items += LanTiles.folder(key, item, LanTiles.stated(item) ?: asked[item.id])
                }
                is DlnaItem.Video -> {
                    val video = LanTiles.video(key, server, item, folder.title) ?: continue
                    entries[key] = LanEntry.Video(video)
                    items += LanTiles.tile(video, item.thumbnailUrl)
                    videos++
                }
            }
        }
        val next = LanTiles.next(start, page, PAGE)
        tallies.getOrPut(folder.key) { Tally() }.let {
            it.total = page.total
            it.others[start] = (page.returned - videos).coerceAtLeast(0)
            it.complete = next == null
        }
        log("folder ${folder.key}: ${page.returned} entries from $start, ${items.size} shown" + (page.total?.let { " of $it" } ?: "") +
            if (asked.isNotEmpty()) ", ${asked.size} subfolder(s) asked for their count" else "")
        FeedPage(items, next?.toString(), folder.title)
    }

    /** How many entries the folder [objectId] holds, by asking for one of them; null when the server does not say. */
    private fun counted(server: MediaServer, objectId: String): Int? = try {
        source.browse(server, objectId, 0, 1).total
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log("a subfolder's count could not be asked: ${e.javaClass.simpleName}")
        null
    }

    /**
     * How many playable files the folder with [folderKey] holds, while its pages are still loading: what Up
     * next shows after "of". Null once every page is in (the loaded list is then the count), and when the
     * server gave no total.
     */
    fun videoCount(folderKey: String): Int? {
        val t = tallies[folderKey] ?: return null
        if (t.complete) return null
        return LanTiles.videoTotal(t.total, t.others.values.sum())
    }

    /** What a folder's pages have told so far. [others] is, by page start, the entries that are not playable files. */
    private class Tally {
        @Volatile var total: Int? = null
        @Volatile var complete = false
        val others = ConcurrentHashMap<Int, Int>()
    }

    private val tallies = ConcurrentHashMap<String, Tally>()

    /** What the tile [key] stands for; null when no page has handed it out. */
    fun entry(key: String): LanEntry? = entries[key]

    /** The file behind [key], when it is one. */
    fun video(key: String): LanVideo? = (entries[key] as? LanEntry.Video)?.video

    private fun MediaServer.listed(online: Boolean) = LanServer(udn, name, LanTiles.detail(this), location, online)

    companion object {
        /** Entries asked for at a time. */
        const val PAGE = DlnaClient.PAGE
        /** The most subfolders on one page that are asked for their count. */
        const val COUNT_CHECKS = 8
    }
}

/**
 * The servers remembered between runs, as text for the app's preferences: one a line, id, address, name and
 * detail, split by tabs. Names come from the network, so tabs and line breaks in them are flattened.
 */
object ServerBook {
    const val MAX = 20

    data class Entry(val id: String, val location: String, val name: String, val detail: String?)

    fun encode(entries: List<Entry>): String =
        entries.joinToString("\n") { e -> listOf(e.id, e.location, e.name, e.detail.orEmpty()).joinToString("\t") { it.flat() } }

    fun decode(text: String?): List<Entry> = text.orEmpty().lines().mapNotNull { line ->
        val f = line.split('\t')
        if (f.size < 3 || f[0].isBlank() || !f[1].startsWith("http")) null
        else Entry(f[0], f[1], f[2].ifBlank { "Media server" }, f.getOrNull(3)?.takeIf { it.isNotBlank() })
    }.distinctBy { it.id }.take(MAX)

    private fun String.flat() = replace(Regex("[\\t\\r\\n]+"), " ").trim()
}
