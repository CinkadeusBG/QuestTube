package com.questtube.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.questtube.lan.LanServer
import com.questtube.lan.LanServers
import com.questtube.playback.FileTracks
import com.questtube.state.LanKeys
import com.questtube.state.LanVideo
import com.questtube.state.Page
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Phase 10: what the owner sees of the media servers. The Network page with the UI Set's real text field, a
 * folder's tiles, the file's details beside the picture, Up next with only the folder in it, and the menu row.
 * Every name and address here is made up.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The screen page: 3.2 m by 1.8 m at the SDK's default 500 dp per metre.
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
class NetworkPagesTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var servers by mutableStateOf(LanServers())
    private val address = mutableStateOf("")
    private val events = ArrayList<String>()

    private fun server(n: Int, online: Boolean?) = LanServer("uuid:$n", "Server $n", "Model · 192.0.2.$n", "http://192.0.2.$n/d.xml", online)

    private fun showNetwork() = compose.setContent {
        NetworkPage(
            servers, LazyListState(), address,
            onScan = { events += "scan" }, onOpen = { events += "open ${it.id}" },
            onForget = { events += "forget ${it.id}" }, onAdd = { events += "add $it" },
        )
    }

    @Test fun whileTheFirstScanRunsThePageSaysSo() {
        servers = LanServers(scanning = true)
        showNetwork()
        compose.onNodeWithText("Network").assertIsDisplayed()
        compose.onNodeWithText("Scanning…").assertIsNotEnabled()
        compose.onNodeWithText("No media server answered.").assertDoesNotExist()
    }

    @Test fun serversThatAnsweredOpenAndTheOneThatDidNotCanOnlyBeForgotten() {
        servers = LanServers(listOf(server(1, true), server(2, false)), scanned = true)
        showNetwork()
        compose.onAllNodesWithTag(NetworkTags.SERVER).assertCountEquals(2)
        compose.onNodeWithText("Server 1").assertIsDisplayed()
        compose.onNodeWithText("Model · 192.0.2.1").assertIsDisplayed()
        compose.onNodeWithText("Model · 192.0.2.2 · Not answering").assertIsDisplayed()
        compose.onNodeWithText("Server 1").performClick()
        compose.onNodeWithText("Server 2").performClick() // greyed: nothing happens
        compose.onNodeWithText("Forget").performClick()
        compose.onNodeWithText("Scan again").assertIsEnabled().performClick()
        assertEquals(listOf("open uuid:1", "forget uuid:2", "scan"), events)
    }

    @Test fun rememberedServersShowBeforeTheScanEnds() {
        servers = LanServers(listOf(server(1, null)), scanning = true)
        showNetwork()
        compose.onNodeWithText("Server 1").assertIsDisplayed()
        compose.onNodeWithText("Model · 192.0.2.1 · Checking…").assertIsDisplayed()
        compose.onNodeWithText("Not answering", substring = true).assertDoesNotExist()
    }

    @Test fun anEmptyNetworkSaysWhatToDo() {
        servers = LanServers(scanned = true)
        showNetwork()
        compose.onNodeWithText("No media server answered.").assertIsDisplayed()
        compose.onNodeWithText("Add a server by its address").assertIsDisplayed()
    }

    @Test fun anAddressIsTypedIntoTheUiSetsFieldAndAdded() {
        servers = LanServers(scanned = true)
        showNetwork()
        compose.onNodeWithText("Add").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput(" 192.0.2.10 ")
        assertEquals(" 192.0.2.10 ", address.value)
        compose.onNodeWithText("Add").assertIsEnabled().performClick()
        assertEquals(listOf("add 192.0.2.10"), events)
    }

    @Test fun enterInTheFieldAddsToo() {
        servers = LanServers(scanned = true)
        showNetwork()
        compose.onNode(hasSetTextAction()).performTextInput("192.0.2.10\n")
        assertEquals("192.0.2.10", address.value)
        assertEquals(listOf("add 192.0.2.10"), events)
    }

    @Test fun aFailedAddShowsItsNoticeAndTheWholePageStillFits() {
        servers = LanServers(listOf(server(1, true), server(2, true), server(3, false)), scanned = true, notice = "No media server answered at that address.")
        showNetwork()
        compose.onNodeWithText("No media server answered at that address.").assertIsDisplayed()
        // Three servers, the notice and the add box, all on the one page without scrolling.
        val add = compose.onNodeWithText("Add").getUnclippedBoundsInRoot()
        assertTrue("the Add button ends at ${add.bottom}", add.bottom <= 900.dp)
    }

    // ---- A folder's tiles ----

    private fun tileWidth(content: @androidx.compose.runtime.Composable () -> Unit) =
        compose.setContent { QtTheme { Box(Modifier.width(359.dp)) { content() } } }

    @Test fun aFolderWithNoPictureShowsAFolder() {
        val folder = PlaylistItem(LanKeys.of("s", "f"), "Box Set", null, "12 items", null)
        tileWidth { FeedTile(folder, placeholder = QtIcons.Folder) {} }
        compose.onNodeWithTag(TileTags.PLACEHOLDER, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Box Set").assertIsDisplayed()
    }

    @Test fun aFileWithNoPictureShowsAFilmAndItsFacts() {
        val file = VideoItem(LanKeys.of("s", "v"), "One", "MKV · 1920×1080", "1:02:03", "1.40 GB", null, null)
        tileWidth { FeedTile(file, placeholder = QtIcons.Film) {} }
        compose.onNodeWithTag(TileTags.PLACEHOLDER, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("One").assertIsDisplayed()
        compose.onNodeWithText("MKV · 1920×1080").assertIsDisplayed()
        compose.onNodeWithText("1:02:03").assertIsDisplayed()
    }

    @Test fun aYouTubeTileWithNoPictureStaysAsItWas() {
        tileWidth { FeedTile(VideoItem("vvvvvvvvvv1", "A title", "A channel", "12:34", "1K views", "1 day ago", null)) {} }
        compose.onNodeWithTag(TileTags.PLACEHOLDER, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun aFolderThatDidNotLoadBlamesTheServerNotTheHeadset() {
        compose.setContent {
            FeedGrid("Videos", com.questtube.browse.FeedState(error = "DlnaException", title = "Videos"), androidx.compose.foundation.lazy.grid.LazyGridState(),
                onLoadMore = {}, onRetry = { events += "retry" }, onSelect = {},
                errorHelp = "The media server didn't answer. Check that it is on, then try again.")
        }
        compose.onNodeWithText("Couldn't load this page.").assertIsDisplayed()
        compose.onNodeWithText("The media server didn't answer. Check that it is on, then try again.").assertIsDisplayed()
        compose.onNodeWithText("Check the headset's connection, then try again.").assertDoesNotExist()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf("retry"), events)
    }

    @Test fun aFileThatCannotBeDecodedOffersNoTryAgain() {
        compose.setContent {
            PlaceholderScreen(problem = "This file can't play here: the headset has no decoder for its picture (MPEG-2).", retryLabel = null, onNext = { events += "next" })
        }
        compose.onNodeWithText("Try again").assertDoesNotExist()
        compose.onNodeWithText("Play next").performClick()
        assertEquals(listOf("next"), events)
    }

    @Test fun soundThatCannotBeDecodedOffersToPlayWithoutIt() {
        compose.setContent {
            PlaceholderScreen(problem = "The headset has no decoder for this file's sound (DTS). It can play without sound.", retryLabel = "Play without sound", onRetry = { events += "silent" })
        }
        compose.onNodeWithText("Play without sound").performClick()
        assertEquals(listOf("silent"), events)
    }

    // ---- Beside the picture ----

    private val file = LanVideo(LanKeys.of("s", "v"), "s", "v", "A Film With A Long Enough Name To Need Two Lines Of The Panel", "http://192.0.2.1/v",
        "video/x-matroska", 11_134_702_551, null, null, null, "Box Set", "Server 1")

    @Test fun theDetailsRowsAreWhatTheServerGaveThenWhatThePlayerRead() {
        assertEquals(listOf("File" to "MKV · 10.37 GB"), LanDetails.rows(file, null, -1))
        assertEquals(listOf("File" to "MKV · 10.37 GB", "Length" to "1:02:03"), LanDetails.rows(file, null, 3_723_000))
        val tracks = FileTracks(
            listOf(FileTracks.Track("video/hevc", true, true, 3840, 2160, 23.976f)),
            listOf(FileTracks.Track("audio/eac3", true, true, channels = 6)),
        )
        assertEquals(
            listOf("File" to "MKV · 10.37 GB", "Length" to "1:02:03", "Picture" to "HEVC · 3840×2160 · 23.976 fps", "Sound" to "Dolby Digital Plus · 5.1"),
            LanDetails.rows(file, tracks, 3_723_000),
        )
        assertEquals("Sound" to "None", LanDetails.rows(file, tracks.copy(audio = emptyList()), 0).last())
        // What the server said about the picture is shown until the player has read the file.
        assertEquals("Picture" to "1920×1080", LanDetails.rows(file.copy(width = 1920, height = 1080), null, 0).last())
    }

    @Test fun theDetailsPanelShowsTheFileItsFolderAndWhySoundIsMissing() {
        val tracks = FileTracks(
            listOf(FileTracks.Track("video/avc", true, true, 1920, 1080, 24f)),
            listOf(FileTracks.Track("audio/vnd.dts", false, false, channels = 6)),
        )
        // The side panel: 1.125 m by 1.8 m.
        compose.setContent { Box(Modifier.size(562.dp, 900.dp)) { LanDetailsPanel(file, tracks, 3_723_000) } }
        compose.onNodeWithText(file.title).assertIsDisplayed()
        compose.onNodeWithText("Box Set", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Server 1", substring = true).assertIsDisplayed()
        compose.onNodeWithText("MKV · 10.37 GB").assertIsDisplayed()
        compose.onNodeWithText("H.264 · 1920×1080 · 24 fps").assertIsDisplayed()
        compose.onNodeWithText("The headset has no decoder for this file's sound (DTS).").assertIsDisplayed()
    }

    @Test fun upNextForAFileIsItsFolderAndNothingRelated() {
        val videos = (1..3).map { VideoItem(LanKeys.of("s", "v$it"), "Episode $it", "MKV", "42:00", "1.40 GB", null, null) }
        compose.setContent {
            Box(Modifier.size(562.dp, 900.dp)) {
                UpNextPanel(
                    QueueView("Box Set", videos, videos[1].id), related = null, active = true, autoplay = true, listState = LazyListState(),
                    onAutoplay = {}, onQueued = { events += "play $it" }, onRelated = { events += "related $it" },
                    onLoadMore = { events += "more" }, onRetry = {}, showRelated = false,
                )
            }
        }
        compose.onNodeWithText("Up next").assertIsDisplayed()
        compose.onNodeWithText("Box Set", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Related").assertDoesNotExist()
        compose.onNodeWithText("Episode 3").assertIsDisplayed().performClick()
        assertTrue("play ${videos[2].id}" in events)
        assertTrue(events.none { it.startsWith("related") })
    }

    @Test fun upNextCountsTheWholeFolderNotOnlyThePagesLoaded() {
        val videos = (1..3).map { VideoItem(LanKeys.of("s", "v$it"), "Episode $it", "MKV", "42:00", "1.40 GB", null, null) }
        val total = androidx.compose.runtime.mutableStateOf<Int?>(547)
        compose.setContent {
            Box(Modifier.size(562.dp, 900.dp)) {
                UpNextPanel(
                    QueueView("Films", videos, videos[1].id, total = total.value), related = null, active = true, autoplay = true, listState = LazyListState(),
                    onAutoplay = {}, onQueued = {}, onRelated = {}, onLoadMore = {}, onRetry = {}, showRelated = false,
                )
            }
        }
        compose.onNodeWithText("Films · 2 of 547").assertIsDisplayed()
        // Every page loaded, or a server that gives no total: the list itself is the count.
        total.value = null
        compose.onNodeWithText("Films · 2 of 3").assertIsDisplayed()
        // A total smaller than what is on show is never believed.
        total.value = 1
        compose.onNodeWithText("Films · 2 of 3").assertIsDisplayed()
    }

    @Test fun theMenuHasANetworkRowThatStaysLitInsideAFolderAndAllRowsFit() {
        var current by mutableStateOf<Page>(Page.Home)
        compose.setContent { Box(Modifier.size(562.dp, 900.dp)) { LeftNav(current) { events += it.toString(); current = it } } }
        compose.onNodeWithText("Network").assertIsDisplayed().performClick()
        assertEquals(listOf("Network"), events)
        current = Page.NetworkFolder("uuid:1", "0", "Server 1")
        compose.onNodeWithText("Network").assertIsDisplayed()
        // Every row is on the panel without scrolling: the last one ends above the panel's foot.
        for (label in listOf("Home", "Shorts", "Subscriptions", "Channels", "Watch later", "History", "Liked", "Playlists", "Network")) {
            val b = compose.onNodeWithText(label).assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("$label ends at ${b.bottom}", b.bottom <= 900.dp)
        }
    }
}
