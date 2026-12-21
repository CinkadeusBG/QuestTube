package com.questtube.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The video's title above the seek bar (the owner, 21 Dec 2026): "when the progress bar is shown it shows the
 * title without having to open the info card". Measured in a box the size of the transport panel.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
class TransportBarTitleTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var title by mutableStateOf<String?>(null)
    private var menuOpen by mutableStateOf(false)

    /** Eight heights in two columns: four rows, the tallest the menu gets. */
    private val qualities = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144).map { QualityOption(it, "${it}p60") }

    private fun show() = compose.setContent {
        // The transport panel: 2.8 m by 1.64 m at the SDK's default 500 dp per metre.
        Box(Modifier.size(PANEL_WIDTH, PANEL_HEIGHT)) {
            TransportBar(
                read = { TransportSnapshot(positionMs = 60_000, durationMs = 1_818_000, bufferedMs = 0, playing = true) },
                onSeekTo = {},
                settings = PlayerSettings(qualities, 2160, 1f, false, {}, {}, {}),
                menuOpen = menuOpen,
                onMenu = {},
                title = title,
            )
        }
    }

    @Test
    fun theTitleSitsAboveTheSeekBar() {
        title = "A walk round the harbour"
        show()
        compose.onNodeWithTag(TRANSPORT_TITLE_TAG).assertTextEquals("A walk round the harbour")
        val t = compose.onNodeWithTag(TRANSPORT_TITLE_TAG).getUnclippedBoundsInRoot()
        val bar = compose.onNodeWithTag(SEEK_BAR_TAG).getUnclippedBoundsInRoot()
        assertTrue("title $t is above the seek bar at ${bar.top}", t.bottom <= bar.top)
        assertTrue("and close to it", bar.top - t.bottom < 24.dp)
        assertEquals("starting at the bar's left end", bar.left, t.left)
        assertTrue("inside the panel", t.top >= 0.dp)
    }

    @Test
    fun aLongTitleStaysOnOneLineInsideTheBar() {
        title = "Short"
        show()
        val oneLine = compose.onNodeWithTag(TRANSPORT_TITLE_TAG).getUnclippedBoundsInRoot()
        title = "A very long title that goes on and on about everything in the video, part one of twelve, " +
            "recorded live at the harbour in the rain with the whole band and three guests | Full concert | 4K HDR"
        compose.waitForIdle()
        val long = compose.onNodeWithTag(TRANSPORT_TITLE_TAG).getUnclippedBoundsInRoot()
        val bar = compose.onNodeWithTag(SEEK_BAR_TAG).getUnclippedBoundsInRoot()
        assertEquals("still one line tall", oneLine.bottom - oneLine.top, long.bottom - long.top)
        assertTrue("it is wider than the short one", long.right > oneLine.right)
        assertTrue("and ends by the seek bar's right end: $long against ${bar.right}", long.right <= bar.right)
    }

    @Test
    fun nothingMovesWhenTheTitleArrives() {
        show()
        compose.onNodeWithTag(TRANSPORT_TITLE_TAG).assertDoesNotExist()
        val before = compose.onNodeWithTag(SEEK_BAR_TAG).getUnclippedBoundsInRoot()
        title = "A walk round the harbour"
        compose.waitForIdle()
        compose.onNodeWithTag(TRANSPORT_TITLE_TAG).assertExists()
        assertEquals(before, compose.onNodeWithTag(SEEK_BAR_TAG).getUnclippedBoundsInRoot())
    }

    @Test
    fun theTallestMenuStillFitsAboveTheTitle() {
        title = "A walk round the harbour"
        menuOpen = true
        show()
        val menu = compose.onNodeWithTag(PLAYER_MENU_TAG).getUnclippedBoundsInRoot()
        val t = compose.onNodeWithTag(TRANSPORT_TITLE_TAG).getUnclippedBoundsInRoot()
        assertTrue("menu top ${menu.top} is inside the panel", menu.top >= 0.dp)
        assertTrue("menu bottom ${menu.bottom} is above the title at ${t.top}", menu.bottom <= t.top)
        assertTrue("the bar reaches the panel's foot", compose.onNodeWithTag(SEEK_BAR_TAG).getUnclippedBoundsInRoot().bottom < PANEL_HEIGHT)
    }

    private companion object {
        val PANEL_WIDTH = 1400.dp
        val PANEL_HEIGHT = 820.dp
    }
}
