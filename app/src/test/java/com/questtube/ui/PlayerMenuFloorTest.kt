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
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.questtube.scene.FloorAdjust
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
 * The floor's height and tilt in the player's settings menu (issue #19, copied there at QA's request,
 * 19 Dec 2026). The menu has to stay inside the transport panel, above the bar, at its tallest.
 */
@RunWith(RobolectricTestRunner::class)
// A screen as large as the panel, so taps on its right side land (the default test screen is a phone).
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
class PlayerMenuFloorTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    /** Eight heights in two columns: four rows, the tallest the Quality column gets. */
    private val qualities = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144).map { QualityOption(it, "${it}p60") }

    private var floor by mutableStateOf(FloorAdjust())

    private fun show() = compose.setContent {
        // The transport panel: 2.8 m by 1.64 m at the SDK's default 500 dp per metre (DpPerMeterDisplayOptions).
        Box(Modifier.size(1400.dp, 820.dp)) {
            TransportBar(
                read = { TransportSnapshot(positionMs = 0, durationMs = 1_818_000, bufferedMs = 0, playing = true) },
                onSeekTo = {},
                settings = PlayerSettings(qualities, 2160, 1f, false, {}, {}, {}, floor = floor, onFloor = { floor = it }),
                menuOpen = true,
                onMenu = {},
            )
        }
    }

    @Test
    fun heightAndTiltFitAboveTheBar() {
        show()
        val bar = compose.onNodeWithTag(SEEK_BAR_TAG).getUnclippedBoundsInRoot()
        for (tag in listOf(FLOOR_HEIGHT_TAG, FLOOR_TILT_TAG, FLOOR_RESET_TAG)) {
            val b = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue("$tag left $b", b.left >= 0.dp)
            assertTrue("$tag right $b", b.right <= 1400.dp)
            assertTrue("$tag top $b", b.top >= 0.dp)
            assertTrue("$tag bottom $b above the bar at ${bar.top}", b.bottom <= bar.top)
        }
    }

    @Test
    fun buttonsStepTheFloor() {
        show()
        fun press(tag: String, which: Int) =
            compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag(tag)))[which].performClick()
        press(FLOOR_HEIGHT_TAG, 1); press(FLOOR_HEIGHT_TAG, 1)
        press(FLOOR_TILT_TAG, 0)
        compose.waitForIdle()
        assertEquals(FloorAdjust(0.2f, -5f), floor)
        press(FLOOR_RESET_TAG, 0)
        compose.waitForIdle()
        assertEquals(FloorAdjust(), floor)
    }
}
