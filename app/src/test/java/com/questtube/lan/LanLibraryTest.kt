package com.questtube.lan

import com.questtube.dlna.BrowsePage
import com.questtube.dlna.DlnaException
import com.questtube.dlna.DlnaItem
import com.questtube.dlna.MediaServer
import com.questtube.dlna.Resource
import com.questtube.state.LanKeys
import com.questtube.state.Page
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 10 (P10-2, P10-3): the app's side of the media servers, against a stand-in network. Made-up names and addresses. */
class LanLibraryTest {
    private fun server(n: Int, name: String = "Server $n") = MediaServer(
        "uuid:server-$n", name, "Maker", "Model $n", "http://192.0.2.$n:8200/desc.xml", "http://192.0.2.$n:8200/cd", "urn:schemas-upnp-org:service:ContentDirectory:1", null,
    )

    private fun res(mime: String = "video/x-matroska", size: Long? = 1_500_000_000, w: Int? = null, h: Int? = null, ms: Long? = null) =
        Resource("http://192.0.2.1:8200/media/x", mime, ms, size, w, h, null, transcoded = false, byteSeek = true, protocolInfo = null)

    private class Net(var found: List<MediaServer> = emptyList()) : LanSource {
        val calls = ArrayList<String>()
        /** The browse calls, with how many entries each asked for. */
        val sized = ArrayList<String>()
        var atAddress = HashMap<String, MediaServer?>()
        var folders = HashMap<String, List<DlnaItem>>()
        var total: Int? = null
        var discoverFails = false
        override fun discover(): List<MediaServer> { calls += "discover"; if (discoverFails) throw java.io.IOException("no network"); return found }
        override fun findAt(host: String): MediaServer? { calls += "findAt $host"; return atAddress[host] }
        override fun describe(location: String): MediaServer? { calls += "describe $location"; return atAddress[location] ?: throw DlnaException("no answer") }
        override fun browse(server: MediaServer, objectId: String, start: Int, count: Int): BrowsePage {
            calls += "browse $objectId $start"
            sized += "browse $objectId $start x$count"
            val all = folders[objectId] ?: throw DlnaException("the server refused: 701 No such object")
            val part = all.drop(start).take(count)
            return BrowsePage(part, part.size, total ?: all.size, 0)
        }
    }

    private class Prefs { var text: String? = null }

    private fun library(scope: kotlinx.coroutines.CoroutineScope, net: Net, prefs: Prefs = Prefs(), locks: ArrayList<String> = ArrayList()) = LanLibrary(
        scope, net, load = { prefs.text }, save = { prefs.text = it },
        multicast = { search -> locks += "lock"; try { search() } finally { locks += "unlock" } },
        io = Dispatchers.Unconfined,
    )

    @Test fun openingThePageScansOnceAndListsWhatAnswered() = runBlocking {
        val net = Net(listOf(server(1), server(2)))
        val locks = ArrayList<String>()
        val lib = library(this, net, locks = locks)
        lib.open(); yield(); yield()
        val s = lib.state.value
        assertEquals(listOf("Server 1", "Server 2"), s.servers.map { it.name })
        assertTrue(s.servers.all { it.online == true })
        assertTrue(s.scanned); assertFalse(s.scanning)
        assertEquals("Model 1 · 192.0.2.1", s.servers[0].detail)
        // The search ran inside the multicast lock, and the lock was let go.
        assertEquals(listOf("lock", "unlock"), locks)
        // Coming back to the page does not search again: only "Scan again" does.
        lib.open(); yield(); yield()
        assertEquals(listOf("discover"), net.calls)
        lib.scan(); yield(); yield()
        assertEquals(listOf("discover", "discover"), net.calls)
    }

    @Test fun serversAreRememberedAndShownAtOnceNextTime() = runBlocking {
        val prefs = Prefs()
        val first = library(this, Net(listOf(server(1), server(2))), prefs)
        first.open(); yield(); yield()
        assertNotNull(prefs.text)

        // The next run: server 2 is off. Both are listed before the scan ends; after it, 2 is greyed.
        val net = Net(listOf(server(1)))
        val lib = library(this, net, prefs)
        lib.open()
        assertEquals(listOf(null, null), lib.state.value.servers.map { it.online })
        assertEquals(listOf("Server 1", "Server 2"), lib.state.value.servers.map { it.name })
        yield(); yield()
        assertEquals(listOf("Server 1" to true, "Server 2" to false), lib.state.value.servers.map { it.name to it.online })
        // The silent one was asked once at its own address, and no more.
        assertEquals(listOf("discover", "describe http://192.0.2.2:8200/desc.xml"), net.calls)
    }

    @Test fun aRememberedServerTheSearchCannotReachIsFoundAtItsOwnAddress() = runBlocking {
        val prefs = Prefs().apply { text = ServerBook.encode(listOf(ServerBook.Entry("uuid:server-9", "http://192.0.2.9:8096/Dlna/x/description.xml", "Jelly", null))) }
        val net = Net(emptyList()).apply { atAddress["http://192.0.2.9:8096/Dlna/x/description.xml"] = server(9, "Jelly") }
        val lib = library(this, net, prefs)
        lib.open(); yield(); yield()
        assertEquals(listOf("Jelly" to true), lib.state.value.servers.map { it.name to it.online })
    }

    @Test fun addByAddressAsksThatMachineAndRemembersIt() = runBlocking {
        val prefs = Prefs()
        val net = Net(emptyList()).apply { atAddress["192.0.2.10"] = server(10, "By address") }
        val lib = library(this, net, prefs)
        lib.open(); yield(); yield()
        assertTrue(lib.state.value.servers.isEmpty())
        lib.add("  192.0.2.10  "); yield(); yield()
        assertEquals(listOf("By address"), lib.state.value.servers.map { it.name })
        assertTrue(lib.state.value.servers[0].online == true)
        assertNull(lib.state.value.notice)
        assertTrue(prefs.text!!.contains("uuid:server-10"))
        assertTrue("findAt 192.0.2.10" in net.calls)
    }

    @Test fun addByADescriptionsAddressReadsThatDescription() = runBlocking {
        val net = Net(emptyList()).apply { atAddress["http://192.0.2.11:41338/rootDesc.xml"] = server(11) }
        val lib = library(this, net)
        lib.add("http://192.0.2.11:41338/rootDesc.xml"); yield(); yield()
        assertEquals(1, lib.state.value.servers.size)
        assertTrue("describe http://192.0.2.11:41338/rootDesc.xml" in net.calls)
    }

    @Test fun addingNothingThereSaysSoAndListsNothing() = runBlocking {
        val lib = library(this, Net(emptyList()))
        lib.add("192.0.2.99"); yield(); yield()
        assertTrue(lib.state.value.servers.isEmpty())
        assertEquals("No media server answered at that address.", lib.state.value.notice)
        assertFalse(lib.state.value.adding)
    }

    @Test fun aSearchThatCannotRunSaysSoAndIsNotRepeated() = runBlocking {
        val net = Net().apply { discoverFails = true }
        val lib = library(this, net)
        lib.open(); yield(); yield()
        assertNotNull(lib.state.value.notice)
        assertTrue(lib.state.value.scanned)
        lib.open(); yield(); yield()
        assertEquals(listOf("discover"), net.calls)
    }

    @Test fun forgettingTakesAServerOffTheListAndOutOfWhatIsRemembered() = runBlocking {
        val prefs = Prefs()
        val lib = library(this, Net(listOf(server(1), server(2))), prefs)
        lib.open(); yield(); yield()
        lib.forget("uuid:server-2")
        assertEquals(listOf("Server 1"), lib.state.value.servers.map { it.name })
        assertFalse(prefs.text!!.contains("uuid:server-2"))
    }

    @Test fun aFolderPageIsTilesAndEachTileIsKnownForWhatItIs() = runBlocking {
        val net = Net(listOf(server(1))).apply {
            folders["0"] = listOf(
                DlnaItem.Folder("C:\\Films\\Box Set", "0", "Box Set", 12, null),
                DlnaItem.Video("C:\\Films\\one.mkv", "0", "One", listOf(res(w = 1920, h = 1080, ms = 3_723_000)), null, "2024-01-02"),
                DlnaItem.Video("no-way-to-play", "0", "Broken", emptyList(), null, null),
            )
        }
        val lib = library(this, net)
        lib.open(); yield(); yield()
        val root = lib.root(lib.state.value.servers.single())
        assertEquals("Server 1", root.title)
        val page = lib.page(root, null)
        assertNull(page.continuation)
        assertEquals(2, page.items.size) // the entry with no way to play it is left out

        val folder = page.items[0] as PlaylistItem
        assertEquals("Box Set", folder.title)
        assertEquals("12 items", folder.videoCount)
        val opened = (lib.entry(folder.id) as LanEntry.Folder).page
        assertEquals(Page.NetworkFolder("uuid:server-1", "C:\\Films\\Box Set", "Box Set"), opened)

        val tile = page.items[1] as VideoItem
        assertTrue(LanKeys.isLan(tile.id))
        assertEquals("One", tile.title)
        assertEquals("MKV · 1920×1080", tile.channel)
        assertEquals("1:02:03", tile.duration)
        assertEquals("1.40 GB", tile.views)
        val video = lib.video(tile.id)!!
        assertEquals("C:\\Films\\one.mkv", video.objectId)
        assertEquals("http://192.0.2.1:8200/media/x", video.url)
        assertEquals("Server 1", video.folder)
        assertEquals("Server 1", video.server)
        assertNull(lib.video(folder.id))
        assertNull(lib.entry("lan:0000000000000000"))
    }

    @Test fun aLargeFolderPagesByWhereTheLastPageEnded() = runBlocking {
        val many = (1..120).map { DlnaItem.Video("v$it", "all", "Video $it", listOf(res()), null, null) }
        val net = Net(listOf(server(1))).apply { folders["all"] = many }
        val lib = library(this, net)
        lib.open(); yield(); yield()
        val folder = Page.NetworkFolder("uuid:server-1", "all", "All")
        val first = lib.page(folder, null)
        assertEquals(50, first.items.size); assertEquals("50", first.continuation)
        val second = lib.page(folder, first.continuation)
        assertEquals("100", second.continuation)
        val third = lib.page(folder, second.continuation)
        assertEquals(20, third.items.size); assertNull(third.continuation)
        assertEquals(listOf("browse all 0", "browse all 50", "browse all 100"), net.calls.filter { it.startsWith("browse") })
    }

    @Test fun subfoldersThatStateNoCountOrZeroAreAskedForIt() = runBlocking {
        val net = Net(listOf(server(1))).apply {
            folders["0"] = listOf(
                DlnaItem.Folder("genres", "0", "Genres", 0, null),      // says 0, holds 18
                DlnaItem.Folder("favourites", "0", "Favourites", 0, null), // says 0, holds none
                DlnaItem.Folder("silent", "0", "Silent", null, null),   // says nothing, and will not answer
                DlnaItem.Folder("box", "0", "Box Set", 12, null),       // says 12: believed, not asked
            )
            folders["genres"] = (1..18).map { DlnaItem.Folder("g$it", "genres", "Genre $it", 3, null) }
            folders["favourites"] = emptyList()
        }
        val lib = library(this, net)
        lib.open(); yield(); yield()
        val page = lib.page(lib.root(lib.state.value.servers.single()), null)
        assertEquals(listOf("18 items", "Empty", "Folder", "12 items"), page.items.map { (it as PlaylistItem).videoCount })
        // One entry asked of each, which is enough for the server to say how many there are.
        assertEquals(listOf("browse 0 0 x50", "browse genres 0 x1", "browse favourites 0 x1", "browse silent 0 x1"), net.sized)
    }

    @Test fun aPageFullOfUncountedSubfoldersAsksNone() = runBlocking {
        val net = Net(listOf(server(1))).apply {
            folders["0"] = (1..LanLibrary.COUNT_CHECKS + 1).map { DlnaItem.Folder("f$it", "0", "Folder $it", 0, null) }
        }
        val lib = library(this, net)
        lib.open(); yield(); yield()
        val page = lib.page(lib.root(lib.state.value.servers.single()), null)
        assertTrue(page.items.all { (it as PlaylistItem).videoCount == "Folder" })
        assertEquals(listOf("browse 0 0 x50"), net.sized)
    }

    @Test fun aFoldersFileCountIsKnownBeforeAllItsPagesAre() = runBlocking {
        // Five subfolders, then 115 files: 120 entries, three pages.
        val mixed = (1..5).map { DlnaItem.Folder("d$it", "mixed", "Series $it", 2, null) } +
            (1..115).map { DlnaItem.Video("v$it", "mixed", "Video $it", listOf(res()), null, null) }
        val net = Net(listOf(server(1))).apply { folders["mixed"] = mixed }
        val lib = library(this, net)
        lib.open(); yield(); yield()
        val folder = Page.NetworkFolder("uuid:server-1", "mixed", "Mixed")
        assertNull(lib.videoCount(folder.key))
        val first = lib.page(folder, null)
        assertEquals(115, lib.videoCount(folder.key))
        val second = lib.page(folder, first.continuation)
        assertEquals(115, lib.videoCount(folder.key))
        // A page loaded twice (after an error) is not counted twice.
        lib.page(folder, null)
        assertEquals(115, lib.videoCount(folder.key))
        // Every page in: the loaded list is the count, so nothing is claimed here.
        lib.page(folder, second.continuation)
        assertNull(lib.videoCount(folder.key))
        // A server that gives no total: nothing is claimed.
        assertNull(lib.videoCount("lan:folder-never-opened"))
    }

    @Test(expected = DlnaException::class)
    fun aFolderOnAServerThatHasNotAnsweredFailsWithoutAsking() = runBlocking<Unit> {
        val lib = library(this, Net())
        lib.page(Page.NetworkFolder("uuid:never-seen", "0", "x"), null)
    }

    @Test fun theServerBookSurvivesOddNamesAndBadLines() {
        val text = ServerBook.encode(listOf(ServerBook.Entry("uuid:a", "http://192.0.2.1/d.xml", "Tab\there\nand a break", "Model · 192.0.2.1")))
        assertEquals(listOf(ServerBook.Entry("uuid:a", "http://192.0.2.1/d.xml", "Tab here and a break", "Model · 192.0.2.1")), ServerBook.decode(text))
        assertTrue(ServerBook.decode(null).isEmpty())
        assertTrue(ServerBook.decode("rubbish\n\tno id\thttp://x\nuuid:b\tnot-an-address\tName").isEmpty())
        assertEquals(1, ServerBook.decode("uuid:a\thttp://h/d\tA\nuuid:a\thttp://h/d\tA again").size)
    }
}
