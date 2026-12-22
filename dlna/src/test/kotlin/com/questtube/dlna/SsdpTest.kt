package com.questtube.dlna

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The search message and its answers. Addresses are from the documentation range (192.0.2.0/24). */
class SsdpTest {
    @Test
    fun theSearchMessageIsWhatUpnpAsksFor() {
        val m = Ssdp.searchMessage()
        assertTrue(m.startsWith("M-SEARCH * HTTP/1.1\r\n"))
        assertTrue(m.contains("HOST: 239.255.255.250:1900\r\n"))
        // The quotes are part of the header's value; servers ignore a search without them.
        assertTrue(m.contains("MAN: \"ssdp:discover\"\r\n"))
        assertTrue(m.contains("MX: 2\r\n"))
        assertTrue(m.contains("ST: urn:schemas-upnp-org:device:MediaServer:1\r\n"))
        assertTrue("a blank line ends it", m.endsWith("\r\n\r\n"))
    }

    @Test
    fun aSearchSentToOneHostNamesItAndCarriesNoWait() {
        val m = Ssdp.searchMessage(host = "192.0.2.10:1900", unicast = true)
        assertTrue(m.contains("HOST: 192.0.2.10:1900\r\n"))
        assertFalse(m.contains("MX:"))
    }

    @Test
    fun anAnswerGivesTheDescriptionAddress() {
        val reply = Ssdp.parseReply(
            "HTTP/1.1 200 OK\r\n" +
                "CACHE-CONTROL: max-age=1800\r\n" +
                "EXT:\r\n" +
                "Location: http://192.0.2.10:8096/dlna/0123/description.xml\r\n" +
                "SERVER: Linux/6.1 UPnP/1.0 Example/1.0\r\n" +
                "ST: urn:schemas-upnp-org:device:MediaServer:1\r\n" +
                "USN: uuid:0123::urn:schemas-upnp-org:device:MediaServer:1\r\n\r\n",
        )!!
        // Header names come in any case, and the address keeps its own colons.
        assertEquals("http://192.0.2.10:8096/dlna/0123/description.xml", reply.location)
        assertEquals("uuid:0123::urn:schemas-upnp-org:device:MediaServer:1", reply.usn)
        assertEquals("urn:schemas-upnp-org:device:MediaServer:1", reply.st)
        assertEquals("Linux/6.1 UPnP/1.0 Example/1.0", reply.server)
    }

    @Test
    fun anythingElseIsNotAnAnswer() {
        // Another device's own search, heard on the same port.
        assertNull(Ssdp.parseReply("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n\r\n"))
        // An announcement, which is not what was asked for.
        assertNull(Ssdp.parseReply("NOTIFY * HTTP/1.1\r\nLOCATION: http://192.0.2.10/d.xml\r\n\r\n"))
        assertNull(Ssdp.parseReply("HTTP/1.1 404 Not Found\r\nLOCATION: http://192.0.2.10/d.xml\r\n\r\n"))
        assertNull("no address, nothing to read", Ssdp.parseReply("HTTP/1.1 200 OK\r\nST: upnp:rootdevice\r\n\r\n"))
        assertNull("only web addresses are followed", Ssdp.parseReply("HTTP/1.1 200 OK\r\nLOCATION: file:///etc/passwd\r\n\r\n"))
        assertNull(Ssdp.parseReply(""))
    }
}
