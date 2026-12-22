package com.questtube.dlna

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketException

/**
 * The client against a small media server of our own on this machine: real UDP and real HTTP, nothing
 * beyond loopback. It answers a search, serves a description, answers `Browse` for two folders, and
 * serves one "file" with and without byte ranges. Everything it holds is made up.
 */
class DlnaClientTest {
    private lateinit var http: HttpServer
    private lateinit var udp: DatagramSocket
    private val requests = ArrayList<String>()
    private val soapActions = ArrayList<String?>()
    private val searches = ArrayList<String>()
    private var jellyfinId: String? = null
    private val host = "127.0.0.1"
    private val base get() = "http://$host:${http.address.port}"

    @Before
    fun start() {
        http = HttpServer.create(InetSocketAddress(InetAddress.getByName(host), 0), 0)
        http.createContext("/") { x -> synchronized(requests) { requests += "${x.requestMethod} ${x.requestURI}" }; route(x) }
        http.start()
        udp = DatagramSocket(InetSocketAddress(InetAddress.getByName(host), 0))
        Thread {
            val buffer = ByteArray(2048)
            while (true) {
                val packet = DatagramPacket(buffer, buffer.size)
                try { udp.receive(packet) } catch (e: SocketException) { return@Thread }
                val text = String(packet.data, 0, packet.length)
                synchronized(searches) { searches += text }
                if (!answersSearches) continue
                val reply = ("HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nEXT:\r\n" +
                    "LOCATION: $base/dlna/desc.xml\r\nST: ${Ssdp.MEDIA_SERVER}\r\nUSN: uuid:test-1::${Ssdp.MEDIA_SERVER}\r\n\r\n").toByteArray()
                udp.send(DatagramPacket(reply, reply.size, packet.socketAddress))
            }
        }.apply { isDaemon = true }.start()
    }

    @After
    fun stop() {
        http.stop(0)
        udp.close()
    }

    private var answersSearches = true

    private fun route(x: HttpExchange) {
        val path = x.requestURI.path
        when {
            path == "/dlna/desc.xml" || (jellyfinId != null && path == "/Dlna/$jellyfinId/description.xml") -> send(x, 200, DESCRIPTION, "text/xml")
            path == "/System/Info/Public" && jellyfinId != null ->
                send(x, 200, """{"LocalAddress":"$base","ServerName":"test","Version":"10.11.0","Id":"$jellyfinId"}""", "application/json")
            path == "/dlna/cd/control" && x.requestMethod == "POST" -> {
                synchronized(soapActions) { soapActions += x.requestHeaders.getFirst("SOAPACTION") }
                val body = String(x.requestBody.readBytes())
                val id = Regex("<ObjectID>(.*?)</ObjectID>").find(body)!!.groupValues[1]
                val start = Regex("<StartingIndex>(\\d+)</StartingIndex>").find(body)!!.groupValues[1].toInt()
                val count = Regex("<RequestedCount>(\\d+)</RequestedCount>").find(body)!!.groupValues[1].toInt()
                val metadata = body.contains("BrowseMetadata")
                when {
                    id == "0" && !metadata -> browse(x, listOf(FOLDER), 1)
                    id == "films" && !metadata -> FILMS.drop(start).take(count).let { browse(x, it, FILMS.size) }
                    id == "film-1" && metadata -> browse(x, listOf(film(1, base)), 1)
                    else -> send(x, 500, FAULT, "text/xml")
                }
            }
            path == "/files/ranged.mkv" -> {
                if (x.requestHeaders.getFirst("Range") == "bytes=0-0") {
                    x.responseHeaders.add("Content-Range", "bytes 0-0/5000000000")
                    send(x, 206, "x", "video/x-matroska")
                } else send(x, 200, "whole", "video/x-matroska")
            }
            // A transcode: no length, the range ignored.
            path == "/files/transcode.ts" -> send(x, 200, "stream", "video/mpeg")
            else -> send(x, 404, "", "text/plain")
        }
    }

    private val FILMS get() = (1..5).map { film(it, base) }

    private fun browse(x: HttpExchange, entries: List<String>, total: Int) {
        val didl = "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
            "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">${entries.joinToString("")}</DIDL-Lite>"
        send(x, 200, "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
            "<u:BrowseResponse xmlns:u=\"$TYPE\"><Result>${escapeXml(didl)}</Result><NumberReturned>${entries.size}</NumberReturned>" +
            "<TotalMatches>$total</TotalMatches><UpdateID>1</UpdateID></u:BrowseResponse></s:Body></s:Envelope>", "text/xml")
    }

    private fun send(x: HttpExchange, code: Int, body: String, type: String) {
        val bytes = body.toByteArray()
        x.responseHeaders.add("Content-Type", type)
        x.sendResponseHeaders(code, bytes.size.toLong().takeIf { it > 0 } ?: -1)
        if (bytes.isNotEmpty()) x.responseBody.use { it.write(bytes) } else x.close()
    }

    @Test
    fun aServerIsFoundDescribedAndBrowsedPageByPage() {
        val lines = ArrayList<String>()
        val client = DlnaClient(log = { lines += it })
        val server = client.discover(waitMs = 600, host = host, port = udp.localPort).single()
        assertEquals("Test Server", server.name)
        assertEquals("uuid:test-1", server.udn)
        assertEquals("$base/dlna/cd/control", server.contentDirectoryUrl)
        // What the server heard was a search for media servers, addressed to it.
        assertTrue(searches.first().startsWith("M-SEARCH * HTTP/1.1\r\n"))
        assertTrue(searches.first().contains("ST: ${Ssdp.MEDIA_SERVER}\r\n"))

        val root = client.browse(server)
        assertEquals(listOf("films"), root.items.map { it.id })
        assertEquals("\"$TYPE#Browse\"", soapActions.single())

        val first = client.browse(server, "films", start = 0, count = 2)
        assertEquals(listOf("film-1", "film-2"), first.items.map { it.id })
        assertEquals(5, first.total)
        val last = client.browse(server, "films", start = 4, count = 2)
        assertEquals(listOf("film-5"), last.items.map { it.id })

        val one = client.item(server, "film-1") as DlnaItem.Video
        assertEquals("Film 1", one.title)
        assertEquals("$base/files/ranged.mkv", one.primary!!.url)

        // The log names what was asked and how it went, never a title.
        assertTrue(lines.any { it.startsWith("browse: HTTP 200") })
        assertTrue(lines.none { it.contains("Film") })
    }

    @Test
    fun oneSearchIsAFewSendsAndThenSilence() {
        DlnaClient().discover(waitMs = 1100, host = host, port = udp.localPort)
        Thread.sleep(300)
        assertEquals("three sends, 400 ms apart, and no more", 3, searches.size)
        // The same server answering three times is still one server, described once.
        assertEquals(1, requests.count { it == "GET /dlna/desc.xml" })
    }

    @Test
    fun aRefusedBrowseSaysWhy() {
        val client = DlnaClient()
        val server = client.describe("$base/dlna/desc.xml")!!
        val e = assertThrows(DlnaException::class.java) { client.browse(server, "gone") }
        assertEquals("the server refused: 701 No such object", e.message)
    }

    @Test
    fun aProbeTellsAFileThatSeeksFromAStreamThatDoesNot() {
        val client = DlnaClient()
        val file = client.probe("$base/files/ranged.mkv")
        assertEquals(206, file.httpCode)
        assertTrue(file.ranges)
        assertEquals("the whole length, not the one byte asked for", 5_000_000_000L, file.length)
        assertEquals("video/x-matroska", file.contentType)

        val stream = client.probe("$base/files/transcode.ts")
        assertEquals(200, stream.httpCode)
        assertEquals(false, stream.ranges)

        assertEquals(404, client.probe("$base/files/missing.mkv").httpCode)
    }

    @Test
    fun aSilentMachineIsNotAServerAndNothingIsAskedOfItTwice() {
        answersSearches = false
        val client = DlnaClient()
        assertTrue(client.discover(waitMs = 500, host = host, port = udp.localPort).isEmpty())
        assertTrue("no description was fetched", requests.isEmpty())
        // Nothing listens here at all.
        assertThrows(DlnaException::class.java) { client.describe("http://$host:1/desc.xml") }
    }

    @Test
    fun aJellyfinThatDoesNotAnswerTheSearchIsFoundByItsOwnAddress() {
        answersSearches = false
        jellyfinId = "0123456789abcdef0123456789abcdef"
        val server = DlnaClient().findAt(host, waitMs = 400, jellyfinPort = http.address.port, ssdpPort = udp.localPort)
        assertNotNull(server)
        assertEquals("$base/Dlna/$jellyfinId/description.xml", server!!.location)
        // Relative to the description's folder.
        assertEquals("$base/Dlna/$jellyfinId/cd/control", server.contentDirectoryUrl)
    }

    @Test
    fun aJellyfinWithoutItsDlnaPluginIsNotAMediaServer() {
        answersSearches = false
        jellyfinId = "0123456789abcdef0123456789abcdef"
        // Its info answers, its /Dlna/ routes do not: what the owner's server did on 21 Dec 2026.
        http.removeContext("/")
        http.createContext("/") { x ->
            if (x.requestURI.path == "/System/Info/Public") send(x, 200, """{"Id":"$jellyfinId"}""", "application/json") else send(x, 404, "", "text/plain")
        }
        assertNull(DlnaClient().findAt(host, waitMs = 400, jellyfinPort = http.address.port, ssdpPort = udp.localPort))
    }

    private companion object {
        const val TYPE = "urn:schemas-upnp-org:service:ContentDirectory:1"

        const val DESCRIPTION = """<?xml version="1.0"?>
<root xmlns="urn:schemas-upnp-org:device-1-0"><device>
<deviceType>urn:schemas-upnp-org:device:MediaServer:1</deviceType>
<friendlyName>Test Server</friendlyName><UDN>uuid:test-1</UDN>
<serviceList><service><serviceType>$TYPE</serviceType><controlURL>cd/control</controlURL></service></serviceList>
</device></root>"""

        const val FOLDER = "<container id=\"films\" parentID=\"0\" childCount=\"5\"><dc:title>Films</dc:title>" +
            "<upnp:class>object.container.storageFolder</upnp:class></container>"

        fun film(n: Int, base: String) = "<item id=\"film-$n\" parentID=\"films\"><dc:title>Film $n</dc:title>" +
            "<upnp:class>object.item.videoItem</upnp:class>" +
            "<res protocolInfo=\"http-get:*:video/x-matroska:DLNA.ORG_OP=01;DLNA.ORG_CI=0\" size=\"5000000000\">$base/files/ranged.mkv</res></item>"

        const val FAULT = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body><s:Fault>" +
            "<faultcode>s:Client</faultcode><faultstring>UPnPError</faultstring><detail><UPnPError xmlns=\"urn:schemas-upnp-org:control-1-0\">" +
            "<errorCode>701</errorCode><errorDescription>No such object</errorDescription></UPnPError></detail></s:Fault></s:Body></s:Envelope>"
    }
}
