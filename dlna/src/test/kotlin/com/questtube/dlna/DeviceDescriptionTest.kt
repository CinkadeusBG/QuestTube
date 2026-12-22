package com.questtube.dlna

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Hand-written descriptions: made-up names, addresses from the documentation range. */
class DeviceDescriptionTest {
    private val location = "http://192.0.2.10:8096/dlna/0123/description.xml"

    private fun description(services: String, extra: String = "", urlBase: String = "") = """
        <?xml version="1.0"?>
        <root xmlns="urn:schemas-upnp-org:device-1-0" xmlns:dlna="urn:schemas-dlna-org:device-1-0">
          <specVersion><major>1</major><minor>0</minor></specVersion>
          $urlBase
          <device>
            <deviceType>urn:schemas-upnp-org:device:MediaServer:1</deviceType>
            <friendlyName>Example Server</friendlyName>
            <manufacturer>Example</manufacturer>
            <modelName>Example Media</modelName>
            <UDN>uuid:0123</UDN>
            <iconList>
              <icon><mimetype>image/png</mimetype><width>48</width><height>48</height><url>/icons/small.png</url></icon>
              <icon><mimetype>image/png</mimetype><width>240</width><height>240</height><url>icons/large.png</url></icon>
            </iconList>
            <serviceList>$services</serviceList>
            $extra
          </device>
        </root>
    """.trimIndent()

    private val contentDirectory = """
        <service>
          <serviceType>urn:schemas-upnp-org:service:ContentDirectory:1</serviceType>
          <serviceId>urn:upnp-org:serviceId:ContentDirectory</serviceId>
          <SCPDURL>contentdirectory/contentdirectory.xml</SCPDURL>
          <controlURL>contentdirectory/control</controlURL>
          <eventSubURL>contentdirectory/events</eventSubURL>
        </service>
    """.trimIndent()

    private val connectionManager = """
        <service>
          <serviceType>urn:schemas-upnp-org:service:ConnectionManager:1</serviceType>
          <controlURL>/connectionmanager/control</controlURL>
        </service>
    """.trimIndent()

    @Test
    fun aMediaServerIsReadWithItsAddressesMadeWhole() {
        val s = DeviceDescription.parse(description(connectionManager + contentDirectory), location)!!
        assertEquals("uuid:0123", s.udn)
        assertEquals("Example Server", s.name)
        assertEquals("Example", s.manufacturer)
        assertEquals("Example Media", s.model)
        assertEquals(location, s.location)
        // Relative to the description's own folder, not to the host's root.
        assertEquals("http://192.0.2.10:8096/dlna/0123/contentdirectory/control", s.contentDirectoryUrl)
        assertEquals("urn:schemas-upnp-org:service:ContentDirectory:1", s.contentDirectoryType)
        assertEquals("the largest icon", "http://192.0.2.10:8096/dlna/0123/icons/large.png", s.iconUrl)
    }

    @Test
    fun urlBaseWinsOverWhereTheDescriptionCameFrom() {
        val s = DeviceDescription.parse(
            description(contentDirectory, urlBase = "<URLBase>http://192.0.2.10:9000/base/</URLBase>"), location,
        )!!
        assertEquals("http://192.0.2.10:9000/base/contentdirectory/control", s.contentDirectoryUrl)
    }

    @Test
    fun aDeviceWithoutAContentDirectoryIsNotAMediaServer() {
        assertNull(DeviceDescription.parse(description(connectionManager), location))
    }

    @Test
    fun aMediaServerInsideAnotherDeviceIsFound() {
        val inner = """
            <deviceList><device>
              <friendlyName>Inner Server</friendlyName><UDN>uuid:4567</UDN>
              <serviceList><service>
                <serviceType>urn:schemas-upnp-org:service:ContentDirectory:3</serviceType>
                <controlURL>/cd3/control</controlURL>
              </service></serviceList>
            </device></deviceList>
        """.trimIndent()
        val s = DeviceDescription.parse(description(connectionManager, extra = inner), location)!!
        assertEquals("uuid:4567", s.udn)
        assertEquals("Inner Server", s.name)
        assertEquals("http://192.0.2.10:8096/cd3/control", s.contentDirectoryUrl)
        // Browse must name the version the server has.
        assertEquals("urn:schemas-upnp-org:service:ContentDirectory:3", s.contentDirectoryType)
    }

    @Test
    fun somethingThatIsNotXmlIsRefusedWithoutQuotingIt() {
        val e = assertThrows(DlnaException::class.java) { DeviceDescription.parse("<html><body>secret words", location) }
        assertEquals(false, e.message!!.contains("secret"))
    }

    @Test
    fun aDescriptionCannotPullInOutsideFiles() {
        val xml = """<?xml version="1.0"?><!DOCTYPE root [<!ENTITY x SYSTEM "file:///etc/hostname">]>""" +
            "<root><device><friendlyName>&x;</friendlyName><UDN>uuid:1</UDN><serviceList><service>" +
            "<serviceType>urn:schemas-upnp-org:service:ContentDirectory:1</serviceType><controlURL>/c</controlURL>" +
            "</service></serviceList></device></root>"
        assertThrows(DlnaException::class.java) { DeviceDescription.parse(xml, location) }
    }
}
