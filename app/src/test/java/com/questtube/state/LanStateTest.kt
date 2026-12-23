package com.questtube.state

import com.questtube.state.AppState.Browsing
import com.questtube.state.AppState.Watching
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 10 (P10-1): the Network pages and a file from a media server in the state. Nothing here is a YouTube video. */
class LanStateTest {
    private fun reduce(s: AppState, vararg intents: Intent) = intents.fold(s) { acc, i -> Reducer.reduce(acc, i) }
    private val server = "uuid:0000-server"
    private val folder = Page.NetworkFolder(server, "C:\\Films\\Some Folder", "Some Folder")
    private val onFolder = Browsing(listOf(PageEntry(Page.Home), PageEntry(Page.Network), PageEntry(folder)))
    private fun file(id: String, title: String = "A Private Title") =
        LanVideo(LanKeys.of(server, id), server, id, title, "http://192.0.2.7:8200/media/$id", "video/x-matroska", 1_000_000)
    private val a = file("a")
    private val b = file("b")

    @Test fun networkOpensFromTheMenuAndAFolderFromIt() {
        val s = reduce(Browsing(AppState.HOME), Intent.Navigate(Page.Network), Intent.Navigate(folder))
        assertEquals(listOf(Page.Home, Page.Network, folder), (s as Browsing).stack.map { it.page })
    }

    @Test fun backWalksOutThroughTheFolders() {
        val inner = Page.NetworkFolder(server, "inner", "Inner")
        val s = reduce(onFolder, Intent.Navigate(inner), Intent.Back)
        assertEquals(onFolder, s)
        assertEquals(Page.Network, (reduce(s, Intent.PressB) as Browsing).page)
    }

    @Test fun pickingAFilePlaysItAsAFileNotAVideoId() {
        val s = reduce(onFolder, Intent.SelectLan(a)) as Watching
        assertEquals(a, s.lan)
        assertEquals(a.key, s.videoId)
        assertTrue(LanKeys.isLan(s.videoId))
        assertEquals(onFolder.stack, s.stack)
        assertFalse(s.menusVisible)
    }

    @Test fun theNextFileReplacesTheOneOnTheScreenAndKeepsTheWayBack() {
        val s = reduce(onFolder, Intent.SelectLan(a), Intent.PressB, Intent.SelectLan(b)) as Watching
        assertEquals(b, s.lan)
        assertFalse(s.menusVisible)
        // Issue #47: Back opens the folder over the file, which plays on; hold B leaves for it.
        assertEquals(s.copy(over = onFolder.stack), reduce(s, Intent.Back))
        assertEquals(onFolder, reduce(s, Intent.HoldB))
    }

    @Test fun theSameFileAgainChangesNothing() {
        val s = reduce(onFolder, Intent.SelectLan(a))
        assertSame(s, reduce(s, Intent.SelectLan(a)))
    }

    /** R43: a file's key must never become a YouTube video to look up. Only SelectLan, which carries the file, plays one. */
    @Test fun aFilesKeyIsNeverPlayedAsAYouTubeVideo() {
        assertSame(onFolder, reduce(onFolder, Intent.SelectVideo(a.key)))
        val watchingFile = reduce(onFolder, Intent.SelectLan(a))
        assertSame(watchingFile, reduce(watchingFile, Intent.SelectVideo(b.key)))
        val watchingVideo = reduce(onFolder, Intent.SelectVideo("dQw4w9WgXcQ"))
        assertSame(watchingVideo, reduce(watchingVideo, Intent.SelectVideo(a.key)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aFileCannotSitUnderAYouTubeId() { Watching(videoId = "dQw4w9WgXcQ", stack = AppState.HOME, lan = a) }

    @Test(expected = IllegalArgumentException::class)
    fun aLanKeyCannotBeWatchedWithoutItsFile() { Watching(videoId = a.key, stack = AppState.HOME) }

    @Test fun aYouTubeVideoAfterAFileIsAYouTubeVideoAgain() {
        val s = reduce(onFolder, Intent.SelectLan(a), Intent.SelectVideo("dQw4w9WgXcQ")) as Watching
        assertNull(s.lan)
        assertEquals("dQw4w9WgXcQ", s.videoId)
    }

    @Test fun settingsOpensOverAFileToo() {
        val s = reduce(onFolder, Intent.SelectLan(a), Intent.Navigate(Page.Settings)) as Watching
        assertEquals(Page.Settings, s.overlay)
        assertEquals(a, s.lan)
    }

    @Test fun holdingBLeavesTheFileForItsFolder() = assertEquals(onFolder, reduce(onFolder, Intent.SelectLan(a), Intent.HoldB))

    @Test fun keysAreStableDifferPerEntryAndSayNothing() {
        assertEquals(LanKeys.of(server, "a"), LanKeys.of(server, "a"))
        assertNotEquals(LanKeys.of(server, "a"), LanKeys.of(server, "b"))
        assertNotEquals(LanKeys.of(server, "a"), LanKeys.of("uuid:other", "a"))
        assertTrue(LanKeys.of(server, "C:\\Films\\Some Folder").matches(Regex("lan:[0-9a-f]{16}")))
        assertFalse(LanKeys.isLan("dQw4w9WgXcQ"))
    }

    /** The state is logged at every transition, in the release build too: no title, path or address may be in it. */
    @Test fun nothingPrivateIsInWhatTheStateLogs() {
        val s = reduce(onFolder, Intent.SelectLan(a))
        val logged = "$s ${Intent.SelectLan(a)} ${Intent.Navigate(folder)} $onFolder"
        for (secret in listOf("A Private Title", "Some Folder", "Films", "192.0.2.7", "media/a")) assertFalse(secret, logged.contains(secret))
        assertTrue(logged.contains(a.key))
    }
}
