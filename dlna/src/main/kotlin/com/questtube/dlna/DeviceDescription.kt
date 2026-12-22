package com.questtube.dlna

import java.net.URI

/** A media server on the network: enough to show it in a list and to browse it. */
data class MediaServer(
    /** `uuid:…`, the same across restarts and address changes. */
    val udn: String,
    /** The name the server gives itself. */
    val name: String,
    val manufacturer: String?,
    val model: String?,
    /** Where its description was read from. */
    val location: String,
    /** Where `Browse` requests go. */
    val contentDirectoryUrl: String,
    /** The ContentDirectory service's full type, version included; `Browse` must name the same one. */
    val contentDirectoryType: String,
    /** The largest icon it offers, if any. */
    val iconUrl: String?,
)

/** Reads a device description (the XML at an SSDP answer's `LOCATION`). */
object DeviceDescription {
    /**
     * The media server in [xml], which was fetched from [location]. Null when the device has no
     * ContentDirectory service, so is not a media server (a router, a renderer, a TV).
     */
    fun parse(xml: String, location: String): MediaServer? {
        val root = Xml.parse(xml).documentElement ?: throw DlnaException("empty description")
        // Addresses in a description may be relative: to URLBase when it has one (UPnP 1.0), else to
        // where the description came from.
        val base = root.text("URLBase") ?: location
        val devices = root.descendants("device")
        for (device in devices) {
            val service = device.child("serviceList")?.children("service")
                ?.firstOrNull { it.text("serviceType")?.contains(":service:ContentDirectory:") == true } ?: continue
            val control = service.text("controlURL") ?: continue
            val udn = device.text("UDN") ?: continue
            val icon = device.child("iconList")?.children("icon")
                ?.maxByOrNull { (it.text("width")?.toIntOrNull() ?: 0) }?.text("url")
            return MediaServer(
                udn = udn,
                name = device.text("friendlyName") ?: udn,
                manufacturer = device.text("manufacturer"),
                model = device.text("modelName"),
                location = location,
                contentDirectoryUrl = resolve(base, control),
                contentDirectoryType = service.text("serviceType")!!,
                iconUrl = icon?.let { resolve(base, it) },
            )
        }
        return null
    }

    /** [ref] made absolute against [base]. A reference that is already absolute is returned as it is. */
    fun resolve(base: String, ref: String): String = try {
        URI(base).resolve(ref.trim()).toString()
    } catch (e: Exception) {
        throw DlnaException("address in the description could not be read", e)
    }
}
