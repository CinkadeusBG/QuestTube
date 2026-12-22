package com.questtube.lan

import com.questtube.dlna.BrowsePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanTilesTest {
    private fun page(returned: Int, total: Int?) = BrowsePage(emptyList(), returned, total, 0)

    @Test fun theNextPageStartsWhereThisOneEnded() {
        assertEquals(50, LanTiles.next(0, page(50, 3240), 50))
        assertEquals(3200, LanTiles.next(3150, page(50, 3240), 50))
        assertNull(LanTiles.next(3200, page(40, 3240), 50))
        // The count includes entries left out of the tiles (music, photos): the next start is still right.
        assertEquals(50, LanTiles.next(0, page(50, 51), 50))
    }

    @Test fun withNoTotalAShortPageIsTheLast() {
        assertEquals(50, LanTiles.next(0, page(50, null), 50))
        assertNull(LanTiles.next(50, page(7, null), 50))
        assertNull(LanTiles.next(0, page(0, null), 50))
        assertNull(LanTiles.next(0, page(0, 10), 50))
    }

    @Test fun aFoldersCornerSaysHowManyItHoldsWhenThatIsKnown() {
        assertEquals("547 items", LanTiles.badge(547))
        assertEquals("1 item", LanTiles.badge(1))
        assertEquals("Empty", LanTiles.badge(0))
        assertEquals("Folder", LanTiles.badge(null))
        fun folder(count: Int?) = com.questtube.dlna.DlnaItem.Folder("id", "0", "Genres", count, null)
        assertEquals(12, LanTiles.stated(folder(12)))
        // A stated 0 is "not counted" on some servers, so it is not believed without asking.
        assertNull(LanTiles.stated(folder(0)))
        assertNull(LanTiles.stated(folder(null)))
        assertEquals("Folder", LanTiles.folder("lan:0", folder(0)).videoCount)
        assertEquals("18 items", LanTiles.folder("lan:0", folder(0), 18).videoCount)
    }

    @Test fun aFoldersPlayableFilesAreItsTotalLessWhatIsNotAFile() {
        assertEquals(547, LanTiles.videoTotal(547, 0))
        assertEquals(205, LanTiles.videoTotal(211, 6))
        assertEquals(0, LanTiles.videoTotal(3, 5))
        assertNull(LanTiles.videoTotal(null, 0))
        assertNull(LanTiles.videoTotal(0, 0))
    }

    @Test fun kindsOfFile() {
        assertEquals("MKV", LanTiles.container("video/x-matroska"))
        assertEquals("MP4", LanTiles.container("video/mp4"))
        assertEquals("WebM", LanTiles.container("video/webm"))
        assertEquals("TS", LanTiles.container("video/mp2t"))
        assertEquals("AVI", LanTiles.container("video/x-msvideo"))
        assertEquals("OGG", LanTiles.container("video/ogg"))
        assertNull(LanTiles.container(null))
    }

    @Test fun sizesAndLengths() {
        assertEquals("10.37 GB", LanTiles.size(11_134_702_551))
        assertEquals("53 MB", LanTiles.size(55_574_528))
        assertEquals("1 KB", LanTiles.size(10))
        assertEquals("8:29", LanTiles.length(509_000))
        assertEquals("1:02:03", LanTiles.length(3_723_999))
        assertEquals("0:05", LanTiles.length(5_000))
    }

    @Test fun aServersHostFromItsAddress() {
        assertEquals("192.0.2.10", LanTiles.host("http://192.0.2.10:8096/Dlna/x/description.xml"))
        assertEquals("nas.local", LanTiles.host("http://nas.local/desc.xml"))
        assertNull(LanTiles.host("not an address"))
    }
}
