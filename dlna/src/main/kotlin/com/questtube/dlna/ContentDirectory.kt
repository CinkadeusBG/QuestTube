package com.questtube.dlna

/**
 * The one UPnP call the app needs: `Browse` on a media server's ContentDirectory. The request and the
 * answer are plain text here, so both are tested without a network; [DlnaClient] sends them.
 */
object ContentDirectory {
    /** The folder every server's tree starts from. */
    const val ROOT = "0"

    /** The `SOAPACTION` header for a `Browse` on [serviceType], quotes included. */
    fun browseAction(serviceType: String): String = "\"$serviceType#Browse\""

    /**
     * The request body. [children] true lists what is inside [objectId], [count] entries from [start];
     * false asks for the one entry [objectId] itself.
     */
    fun browseRequest(serviceType: String, objectId: String, start: Int, count: Int, children: Boolean = true): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
            "<s:Body><u:Browse xmlns:u=\"${escapeXml(serviceType)}\">" +
            "<ObjectID>${escapeXml(objectId)}</ObjectID>" +
            "<BrowseFlag>${if (children) "BrowseDirectChildren" else "BrowseMetadata"}</BrowseFlag>" +
            "<Filter>*</Filter>" +
            "<StartingIndex>${if (children) start else 0}</StartingIndex>" +
            "<RequestedCount>${if (children) count else 1}</RequestedCount>" +
            "<SortCriteria></SortCriteria>" +
            "</u:Browse></s:Body></s:Envelope>"

    /**
     * Reads a `Browse` answer. A refusal (a SOAP fault, such as "no such object") is a [DlnaException]
     * carrying the server's code and words.
     */
    fun parseBrowseResponse(xml: String, log: (String) -> Unit = {}): BrowsePage {
        val root = Xml.parse(xml).documentElement ?: throw DlnaException("empty answer")
        root.descendants("Fault").firstOrNull()?.let { fault ->
            val code = fault.descendants("errorCode").firstOrNull()?.textContent?.trim()
            val words = fault.descendants("errorDescription").firstOrNull()?.textContent?.trim()
                ?: fault.descendants("faultstring").firstOrNull()?.textContent?.trim()
            throw DlnaException("the server refused: ${listOfNotNull(code, words).joinToString(" ").ifEmpty { "no reason given" }}")
        }
        val response = root.descendants("BrowseResponse").firstOrNull() ?: throw DlnaException("not a Browse answer")
        val result = response.child("Result")?.textContent.orEmpty()
        val (items, skipped) = if (result.isBlank()) emptyList<DlnaItem>() to 0 else Didl.parse(result, log)
        val returned = response.text("NumberReturned")?.toIntOrNull() ?: (items.size + skipped)
        // 0 with entries returned means "not counted", which UPnP allows.
        val total = response.text("TotalMatches")?.toIntOrNull()?.takeIf { it > 0 || returned == 0 }
        return BrowsePage(items, returned, total, skipped)
    }
}
