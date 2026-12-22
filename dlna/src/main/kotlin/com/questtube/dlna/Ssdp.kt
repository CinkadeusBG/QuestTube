package com.questtube.dlna

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException

/** One answer to a search: where the device's description is. */
data class SsdpReply(
    /** The description's URL, from the `LOCATION` header. */
    val location: String,
    /** `uuid:…::urn:…`, the device's unique name with what answered. */
    val usn: String?,
    /** The search target it answered for. */
    val st: String?,
    /** The server's own line about itself, e.g. its OS and UPnP stack. */
    val server: String?,
)

/**
 * Finding media servers on the local network (SSDP, the discovery half of UPnP): one small UDP message to
 * a multicast address, and every server answers the sender directly with the address of its description.
 *
 * A search is a few sends and then silence. Nothing here polls or listens in the background.
 */
object Ssdp {
    const val GROUP = "239.255.255.250"
    const val PORT = 1900
    const val MEDIA_SERVER = "urn:schemas-upnp-org:device:MediaServer:1"

    /**
     * The search message. [mxSeconds] is how long servers may wait before answering, which spreads the
     * answers out; a search sent to one host ([unicast]) carries none, as UPnP 1.1 asks.
     */
    fun searchMessage(st: String = MEDIA_SERVER, mxSeconds: Int = 2, host: String = "$GROUP:$PORT", unicast: Boolean = false): String =
        buildString {
            append("M-SEARCH * HTTP/1.1\r\n")
            append("HOST: $host\r\n")
            append("MAN: \"ssdp:discover\"\r\n")
            if (!unicast) append("MX: $mxSeconds\r\n")
            append("ST: $st\r\n")
            append("USER-AGENT: QuestTube/1 UPnP/1.1\r\n")
            append("\r\n")
        }

    /** Reads one answer. Null for anything that is not a `200 OK` with a `LOCATION`. */
    fun parseReply(text: String): SsdpReply? {
        val lines = text.split("\r\n", "\n")
        val status = lines.firstOrNull()?.trim() ?: return null
        if (!status.startsWith("HTTP/1.") || status.split(' ').getOrNull(1) != "200") return null
        val headers = HashMap<String, String>()
        for (line in lines.drop(1)) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
        val location = headers["location"]?.takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: return null
        return SsdpReply(location, headers["usn"], headers["st"], headers["server"])
    }

    /**
     * Searches for [waitMs] and returns the answers, one per description address.
     *
     * With no [host] the search goes to the multicast group from every local IPv4 interface that is up, so
     * a VPN or virtual adapter cannot swallow it. With a [host] it goes to that one machine's port 1900,
     * which finds a server whose address is known when multicast does not get through.
     *
     * UDP is not reliable, so the message goes out [sends] times, 400 ms apart. [log] is told what was
     * sent and what failed, never the answers' contents. [port] is 1900 everywhere but in tests.
     */
    fun search(
        st: String = MEDIA_SERVER,
        waitMs: Long = 3000,
        sends: Int = 3,
        host: String? = null,
        port: Int = PORT,
        log: (String) -> Unit = {},
    ): List<SsdpReply> {
        val target = InetSocketAddress(InetAddress.getByName(host ?: GROUP), port)
        val message = searchMessage(st, host = "${host ?: GROUP}:$port", unicast = host != null).toByteArray(Charsets.US_ASCII)
        val sockets = if (host != null) listOf(DatagramSocket()) else multicastSockets(log).ifEmpty {
            log("no usable network interface listed: sending from the default one")
            listOf(DatagramSocket())
        }
        val found = LinkedHashMap<String, SsdpReply>()
        try {
            for (s in sockets) s.soTimeout = RECEIVE_SLICE_MS
            val buffer = ByteArray(8192)
            val start = System.nanoTime() / 1_000_000
            var sent = 0
            while (true) {
                val now = System.nanoTime() / 1_000_000 - start
                if (now >= waitMs) break
                if (sent < sends && now >= sent * SEND_GAP_MS) {
                    for (s in sockets) {
                        try {
                            s.send(DatagramPacket(message, message.size, target))
                        } catch (e: Exception) {
                            log("send failed on one interface: ${e.javaClass.simpleName}")
                        }
                    }
                    sent++
                }
                for (s in sockets) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        s.receive(packet)
                    } catch (e: SocketTimeoutException) {
                        continue
                    } catch (e: Exception) {
                        log("receive failed on one interface: ${e.javaClass.simpleName}")
                        continue
                    }
                    val reply = parseReply(String(packet.data, packet.offset, packet.length, Charsets.UTF_8)) ?: continue
                    found.putIfAbsent(reply.location, reply)
                }
            }
            log("search sent $sent time(s) from ${sockets.size} interface(s): ${found.size} description address(es)")
        } finally {
            for (s in sockets) runCatching { s.close() }
        }
        return found.values.toList()
    }

    /** One socket per local IPv4 address on an interface that is up and can do multicast. */
    private fun multicastSockets(log: (String) -> Unit): List<DatagramSocket> {
        val out = ArrayList<DatagramSocket>()
        val interfaces = try {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        } catch (e: Exception) {
            log("could not list network interfaces: ${e.javaClass.simpleName}")
            emptyList()
        }
        for (nif in interfaces) {
            val usable = runCatching { nif.isUp && !nif.isLoopback && nif.supportsMulticast() }.getOrDefault(false)
            if (!usable) continue
            for (address in nif.inetAddresses.toList().filterIsInstance<Inet4Address>()) {
                try {
                    out += MulticastSocket(InetSocketAddress(address, 0)).apply {
                        networkInterface = nif
                        timeToLive = 2
                    }
                } catch (e: Exception) {
                    log("could not open a socket on ${nif.name}: ${e.javaClass.simpleName}")
                }
            }
        }
        return out
    }

    private const val SEND_GAP_MS = 400L
    private const val RECEIVE_SLICE_MS = 40
}
