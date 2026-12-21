package com.questtube.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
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
 * Issue #37, "Need indication on the video tiles of watch progress or at least 'has been watched'": the red
 * bar along a tile's thumbnail and the word "Watched", on the grid's real tile at its real width.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
class WatchedMarkTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var item by mutableStateOf(video(null))
    private var here by mutableStateOf<Int?>(null)

    // No thumbnail address, so nothing is fetched.
    private fun video(watched: Int?) = VideoItem("vvvvvvvvvv1", "A title", "A channel", "12:34", "1K views", "1 day ago", null, watchedPercent = watched)

    /** One tile at the width it has in the four-column grid of the 1600 dp page. */
    private fun show() = compose.setContent {
        QtTheme { Box(Modifier.width(359.dp)) { FeedTile(item, watchedHere = here) {} } }
    }

    private fun fraction(): Float = (compose.onNodeWithTag(WatchedTags.BAR, useUnmergedTree = true).fetchSemanticsNode()
        .config[SemanticsProperties.ProgressBarRangeInfo] as ProgressBarRangeInfo).current

    private fun width(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot().let { it.right - it.left }

    @Test fun anUnwatchedVideoHasNoMark() {
        show()
        compose.onNodeWithTag(WatchedTags.BAR, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Watched").assertDoesNotExist()
        compose.onNodeWithText("12:34").assertIsDisplayed()
    }

    @Test fun aPartWatchedVideoHasABarThatLong() {
        item = video(40)
        show()
        assertEquals(0.40f, fraction(), 0.001f)
        val bar = width(WatchedTags.BAR)
        val red = width(WatchedTags.FILL)
        assertTrue("the bar runs the thumbnail's width ($bar)", bar > 300.dp)
        assertEquals("two fifths of it is red", 0.40f, red / bar, 0.01f)
        compose.onNodeWithText("Watched").assertDoesNotExist()
        // The bar is under the duration, not over it.
        val barTop = compose.onNodeWithTag(WatchedTags.BAR, useUnmergedTree = true).getUnclippedBoundsInRoot().top
        val durationBottom = compose.onNodeWithText("12:34", useUnmergedTree = true).getUnclippedBoundsInRoot().bottom
        assertTrue("duration ends at $durationBottom, bar starts at $barTop", durationBottom <= barTop)
    }

    @Test fun aWatchedVideoSaysSoBesideItsDuration() {
        item = video(100)
        show()
        assertEquals(1f, fraction(), 0.001f)
        assertEquals(width(WatchedTags.BAR), width(WatchedTags.FILL))
        val watched = compose.onNodeWithText("Watched", useUnmergedTree = true)
        watched.assertIsDisplayed()
        val w = watched.getUnclippedBoundsInRoot()
        val d = compose.onNodeWithText("12:34", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("\"Watched\" (to ${w.right}) is left of the duration (from ${d.left})", w.right < d.left)
    }

    @Test fun whatWasWatchedHereShowsOnAListLoadedBefore() {
        show()
        compose.onNodeWithTag(WatchedTags.BAR, useUnmergedTree = true).assertDoesNotExist()
        here = 55
        compose.waitForIdle()
        assertEquals(0.55f, fraction(), 0.001f)
        here = 96
        compose.waitForIdle()
        compose.onNodeWithText("Watched").assertIsDisplayed()
    }

    @Test fun aBarelyStartedVideosRedPartIsStillWideEnoughToSee() {
        item = video(1)
        show()
        assertEquals("the figure itself is not rounded up", 0.01f, fraction(), 0.001f)
        assertTrue("red part ${width(WatchedTags.FILL)}", width(WatchedTags.FILL) >= 18.dp)
    }

    @Test fun theLargerFigureWins() {
        item = video(100)
        here = 10
        show()
        assertEquals("starting it again does not unwatch it", 1f, fraction(), 0.001f)
    }
}
