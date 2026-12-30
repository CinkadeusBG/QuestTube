package com.questtube.playback

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Issue #52: the list of videos that play in mono. */
class MonoVideosTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file() = File(tmp.root, "mono-videos.txt")

    @Test fun addRemoveSaveAndLoadAgain() {
        val a = MonoVideos(file())
        assertEquals(0, a.size)
        assertTrue(a.set("abcdefghijk", true))
        assertTrue(a.contains("abcdefghijk"))
        assertTrue(a.set("lan:0123456789abcdef", true))
        assertEquals(2, a.size)

        val b = MonoVideos(file())
        assertTrue(b.contains("abcdefghijk"))
        assertTrue(b.contains("lan:0123456789abcdef"))
        assertTrue(b.set("abcdefghijk", false))
        assertFalse(b.contains("abcdefghijk"))

        val c = MonoVideos(file())
        assertFalse(c.contains("abcdefghijk"))
        assertTrue(c.contains("lan:0123456789abcdef"))
        assertEquals(1, c.size)
        assertEquals("lan:0123456789abcdef\n", file().readText())
    }

    @Test fun aMissingFileIsAnEmptyList() {
        val list = MonoVideos(file())
        assertEquals(0, list.size)
        assertFalse(list.contains("abcdefghijk"))
        assertFalse(file().exists())
    }

    @Test fun rubbishInTheFileIsSkipped() {
        file().writeText("\n  \nabcdefghijk\nthis key is far too long to be a real video id or a lan key and must be skipped\nnot a key with spaces\n")
        val list = MonoVideos(file())
        assertTrue(list.contains("abcdefghijk"))
        assertEquals(1, list.size)
    }

    @Test fun aFailedSaveLeavesTheOldFile() {
        val f = file()
        f.writeText("keep-me-now\n")
        val list = MonoVideos(f)
        assertTrue(list.contains("keep-me-now"))
        val dir = tmp.root
        assertTrue(dir.setWritable(false))
        try {
            list.set("abcdefghijk", true)
            // Memory took the new key; the file on disk is still the old one.
            assertTrue(list.contains("abcdefghijk"))
            dir.setWritable(true)
            assertEquals("keep-me-now\n", f.readText())
        } finally {
            dir.setWritable(true)
        }
    }

    @Test fun theCapDropsTheOldest() {
        val list = MonoVideos(file())
        for (i in 1..MonoVideos.MAX) {
            assertTrue(list.set("k$i", true))
        }
        assertEquals(MonoVideos.MAX, list.size)
        assertTrue(list.contains("k1"))
        assertTrue(list.set("newest", true))
        assertEquals(MonoVideos.MAX, list.size)
        assertFalse(list.contains("k1"))
        assertTrue(list.contains("k2"))
        assertTrue(list.contains("newest"))

        val again = MonoVideos(file())
        assertEquals(MonoVideos.MAX, again.size)
        assertFalse(again.contains("k1"))
        assertTrue(again.contains("newest"))
    }
}
