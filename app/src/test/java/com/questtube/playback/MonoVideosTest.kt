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

    private fun file() = File(tmp.root, MonoVideos.FILE_NAME)

    @Test fun addRemoveSaveAndLoadAgain() {
        val a = MonoVideos(file())
        assertEquals(0, a.size)
        assertTrue(a.set("aaaaaaaaaaa", true))
        assertTrue(a.set("bbbbbbbbbbb", true))
        assertTrue(a.contains("aaaaaaaaaaa"))
        assertTrue(a.set("aaaaaaaaaaa", false))
        assertFalse(a.contains("aaaaaaaaaaa"))
        assertEquals(listOf("bbbbbbbbbbb"), file().readLines())

        val b = MonoVideos(file())
        assertTrue(b.contains("bbbbbbbbbbb"))
        assertFalse(b.contains("aaaaaaaaaaa"))
        assertEquals(1, b.size)
    }

    @Test fun aMissingFileIsAnEmptyList() {
        val list = MonoVideos(file())
        assertEquals(0, list.size)
        assertFalse(list.contains("aaaaaaaaaaa"))
        assertFalse(file().exists())
    }

    @Test fun rubbishInTheFileIsSkipped() {
        file().writeText("\n  \naaaaaaaaaaa\n${"x".repeat(MonoVideos.MAX_KEY + 1)}\nnot a key but short\nbbbbbbbbbbb\n")
        val list = MonoVideos(file())
        assertTrue(list.contains("aaaaaaaaaaa"))
        assertTrue(list.contains("bbbbbbbbbbb"))
        assertTrue(list.contains("not a key but short"))
        assertEquals(3, list.size)
    }

    @Test fun anUnreadableFileIsAnEmptyList() {
        val dir = tmp.newFolder(MonoVideos.FILE_NAME)
        File(dir, "inside").writeText("aaaaaaaaaaa")
        val list = MonoVideos(File(tmp.root, MonoVideos.FILE_NAME))
        assertEquals(0, list.size)
    }

    @Test fun aFailedSaveLeavesTheOldFile() {
        val list = MonoVideos(file())
        assertTrue(list.set("aaaaaaaaaaa", true))
        val kept = file().readText()
        assertTrue(file().delete())
        assertTrue(file().mkdir())
        File(file(), "block").writeText("x")
        list.set("bbbbbbbbbbb", true)
        assertTrue("the path is still the directory the failed save could not replace", file().isDirectory)
        assertEquals(kept, "aaaaaaaaaaa\n")
        assertTrue(list.contains("aaaaaaaaaaa"))
        assertTrue(list.contains("bbbbbbbbbbb"))
    }

    @Test fun theCapDropsTheOldest() {
        val list = MonoVideos(file())
        repeat(MonoVideos.CAP) { i -> assertTrue(list.set("k$i", true)) }
        assertEquals(MonoVideos.CAP, list.size)
        assertTrue(list.set("newest", true))
        assertEquals(MonoVideos.CAP, list.size)
        assertFalse(list.contains("k0"))
        assertTrue(list.contains("k1"))
        assertTrue(list.contains("newest"))

        val loaded = MonoVideos(file())
        assertEquals(MonoVideos.CAP, loaded.size)
        assertFalse(loaded.contains("k0"))
        assertTrue(loaded.contains("newest"))
    }
}
