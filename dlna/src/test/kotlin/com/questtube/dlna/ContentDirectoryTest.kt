package com.questtube.dlna

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** `Browse` requests and answers. Every title, id and address here is made up. */
class ContentDirectoryTest {
    private val type = "urn:schemas-upnp-org:service:ContentDirectory:1"

    private val didl = """
        <DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/"
            xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/" xmlns:dlna="urn:schemas-dlna-org:metadata-1-0/">
          <container id="folder-1" parentID="0" restricted="1" searchable="1" childCount="12">
            <dc:title>Films &amp; Shorts</dc:title>
            <upnp:class>object.container.storageFolder</upnp:class>
          </container>
          <item id="video-1" parentID="folder-1" restricted="1">
            <dc:title>Example Film (2001)</dc:title>
            <dc:date>2001-05-04</dc:date>
            <upnp:class>object.item.videoItem.movie</upnp:class>
            <upnp:albumArtURI dlna:profileID="JPEG_TN">http://192.0.2.10:8096/art/video-1.jpg</upnp:albumArtURI>
            <res protocolInfo="http-get:*:video/mpeg:DLNA.ORG_PN=MPEG_TS_SD_EU;DLNA.ORG_OP=10;DLNA.ORG_CI=1;DLNA.ORG_FLAGS=01500000000000000000000000000000"
                 duration="1:42:07.500" resolution="1280x720">http://192.0.2.10:8096/videos/video-1/stream.ts?profile=tv</res>
            <res protocolInfo="http-get:*:video/x-matroska:DLNA.ORG_OP=01;DLNA.ORG_CI=0"
                 duration="1:42:07.500" size="8589934592" resolution="3840x2160" bitrate="1048576">http://192.0.2.10:8096/videos/video-1/stream.mkv?static=true</res>
            <res protocolInfo="http-get:*:text/srt:*">http://192.0.2.10:8096/videos/video-1/subtitles.srt</res>
            <res protocolInfo="http-get:*:image/jpeg:DLNA.ORG_PN=JPEG_TN">http://192.0.2.10:8096/art/video-1.jpg</res>
          </item>
          <item id="song-1" parentID="folder-1" restricted="1">
            <dc:title>Example Song</dc:title>
            <upnp:class>object.item.audioItem.musicTrack</upnp:class>
            <res protocolInfo="http-get:*:audio/flac:*" duration="0:03:10">http://192.0.2.10:8096/audio/song-1.flac</res>
          </item>
          <item id="photo-1" parentID="folder-1">
            <dc:title>Example Photo</dc:title>
            <upnp:class>object.item.imageItem.photo</upnp:class>
            <res protocolInfo="http-get:*:image/jpeg:*">http://192.0.2.10:8096/photo-1.jpg</res>
          </item>
        </DIDL-Lite>
    """.trimIndent()

    private fun answer(result: String, returned: Int, total: Int) =
        "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
            "<u:BrowseResponse xmlns:u=\"$type\"><Result>${escapeXml(result)}</Result>" +
            "<NumberReturned>$returned</NumberReturned><TotalMatches>$total</TotalMatches><UpdateID>7</UpdateID>" +
            "</u:BrowseResponse></s:Body></s:Envelope>"

    @Test
    fun theRequestNamesTheFolderThePageAndTheServersOwnServiceVersion() {
        val v3 = "urn:schemas-upnp-org:service:ContentDirectory:3"
        val body = ContentDirectory.browseRequest(v3, "a&b<c", start = 50, count = 25)
        assertTrue(body.contains("<u:Browse xmlns:u=\"$v3\">"))
        assertTrue("an id is data, not markup", body.contains("<ObjectID>a&amp;b&lt;c</ObjectID>"))
        assertTrue(body.contains("<BrowseFlag>BrowseDirectChildren</BrowseFlag>"))
        assertTrue(body.contains("<StartingIndex>50</StartingIndex>"))
        assertTrue(body.contains("<RequestedCount>25</RequestedCount>"))
        assertEquals("\"$v3#Browse\"", ContentDirectory.browseAction(v3))
        // The request is itself XML a server must be able to read.
        Xml.parse(body)
    }

    @Test
    fun askingForOneEntryItselfIsTheOtherFlag() {
        val body = ContentDirectory.browseRequest(type, "video-1", start = 50, count = 25, children = false)
        assertTrue(body.contains("<BrowseFlag>BrowseMetadata</BrowseFlag>"))
        assertTrue(body.contains("<StartingIndex>0</StartingIndex>"))
        assertTrue(body.contains("<RequestedCount>1</RequestedCount>"))
    }

    @Test
    fun aPageGivesFoldersAndVideosAndCountsTheRest() {
        val page = ContentDirectory.parseBrowseResponse(answer(didl, returned = 4, total = 12))
        assertEquals(4, page.returned)
        assertEquals(12, page.total)
        assertEquals("the song and the photo", 2, page.skipped)
        assertEquals(listOf("folder-1", "video-1"), page.items.map { it.id })

        val folder = page.items[0] as DlnaItem.Folder
        assertEquals("Films & Shorts", folder.title)
        assertEquals("0", folder.parentId)
        assertEquals(12, folder.childCount)

        val video = page.items[1] as DlnaItem.Video
        assertEquals("Example Film (2001)", video.title)
        assertEquals("2001-05-04", video.date)
        assertEquals("http://192.0.2.10:8096/art/video-1.jpg", video.thumbnailUrl)
        assertEquals("the subtitle and the picture are not ways to play it", 2, video.resources.size)
    }

    @Test
    fun theFileAsItIsIsPreferredToATranscode() {
        val video = ContentDirectory.parseBrowseResponse(answer(didl, 4, 12)).items[1] as DlnaItem.Video
        val (transcode, direct) = video.resources
        assertTrue(transcode.transcoded)
        assertEquals("time seek only", false, transcode.byteSeek)
        assertNull(transcode.sizeBytes)

        assertEquals(direct, video.primary)
        assertFalse(direct.transcoded)
        assertEquals(true, direct.byteSeek)
        assertEquals("video/x-matroska", direct.mime)
        assertEquals("over 4 GB, so not an Int", 8_589_934_592L, direct.sizeBytes)
        assertEquals(3840, direct.width)
        assertEquals(2160, direct.height)
        assertEquals(1_048_576L, direct.bitrate)
        assertEquals(6_127_500L, direct.durationMs)
        assertEquals("the address keeps its query", "http://192.0.2.10:8096/videos/video-1/stream.mkv?static=true", direct.url)
    }

    @Test
    fun durationsAreReadAndNonsenseIsNot() {
        assertEquals(190_000L, Didl.durationMs("0:03:10"))
        assertEquals(3_723_250L, Didl.durationMs("01:02:03.250"))
        assertEquals(360_000_000L, Didl.durationMs("100:00:00"))
        assertNull("servers send zero for unknown", Didl.durationMs("0:00:00"))
        assertNull(Didl.durationMs("3:10"))
        assertNull(Didl.durationMs("0:61:00"))
        assertNull(Didl.durationMs("soon"))
    }

    @Test
    fun aBareAmpersandInATitleDoesNotLoseThePage() {
        val broken = didl.replace("Films &amp; Shorts", "Films & Shorts")
            .replace("stream.mkv?static=true", "stream.mkv?static=true&x=1")
        val page = ContentDirectory.parseBrowseResponse(answer(broken, 4, 12))
        assertEquals("Films & Shorts", page.items[0].title)
        assertEquals("http://192.0.2.10:8096/videos/video-1/stream.mkv?static=true&x=1", (page.items[1] as DlnaItem.Video).primary!!.url)
    }

    @Test
    fun anEntryThatCannotBeReadIsSkippedNotFatal() {
        val odd = didl.replace("<container id=\"folder-1\"", "<container")
        val page = ContentDirectory.parseBrowseResponse(answer(odd, 4, 12))
        assertEquals(listOf("video-1"), page.items.map { it.id })
        assertEquals(3, page.skipped)
    }

    @Test
    fun anEmptyFolderIsAnEmptyPage() {
        val empty = "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\"></DIDL-Lite>"
        val page = ContentDirectory.parseBrowseResponse(answer(empty, 0, 0))
        assertTrue(page.items.isEmpty())
        assertEquals(0, page.total)
        assertEquals(0, page.skipped)
    }

    @Test
    fun aTotalOfZeroWithEntriesMeansNotCounted() {
        assertNull(ContentDirectory.parseBrowseResponse(answer(didl, 4, 0)).total)
    }

    @Test
    fun aRefusalCarriesTheServersCodeAndWords() {
        val fault = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body><s:Fault>" +
            "<faultcode>s:Client</faultcode><faultstring>UPnPError</faultstring><detail>" +
            "<UPnPError xmlns=\"urn:schemas-upnp-org:control-1-0\"><errorCode>701</errorCode>" +
            "<errorDescription>No such object</errorDescription></UPnPError></detail></s:Fault></s:Body></s:Envelope>"
        val e = assertThrows(DlnaException::class.java) { ContentDirectory.parseBrowseResponse(fault) }
        assertEquals("the server refused: 701 No such object", e.message)
    }

    @Test
    fun anAnswerToSomethingElseIsRefused() {
        assertThrows(DlnaException::class.java) {
            ContentDirectory.parseBrowseResponse("<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"x\"><s:Body/></s:Envelope>")
        }
    }
}
