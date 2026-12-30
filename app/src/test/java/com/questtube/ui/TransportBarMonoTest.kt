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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

/** Issue #52: the Mono button on the transport bar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
class TransportBarMonoTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var mono by mutableStateOf(false)
    private var presses = ArrayList<Boolean>()
    private var showButton by mutableStateOf(true)
    private var live by mutableStateOf(false)
    private var menuOpen by mutableStateOf(false)

    private fun show() = compose.setContent {
        Box(Modifier.size(PANEL_WIDTH, PANEL_HEIGHT)) {
            TransportBar(
                read = {
                    TransportSnapshot(
                        positionMs = 60_000,
                        durationMs = 1_818_000,
                        bufferedMs = 0,
                        playing = true,
                        live = live,
                        behindMs = if (live) 45_000 else 0,
                    )
                },
                onSeekTo = {},
                settings = PlayerSettings(emptyList(), null, 1f, false, {}, {}, {}),
                menuOpen = menuOpen,
                onMenu = { menuOpen = it },
                title = "A walk round the harbour",
                mono = mono,
                onMono = if (showButton) { on -> presses += on; mono = on } else null,
            )
        }
    }

    @Test
    fun theButtonIsThereAndAPressAsksForTheOtherValue() {
        show()
        compose.onNodeWithTag(MONO_TAG).assertIsDisplayed()
        compose.onNodeWithText("Mono").assertIsDisplayed()
        compose.onNodeWithTag(MONO_TAG).performClick()
        compose.waitForIdle()
        assertEquals(listOf(true), presses)
        compose.onNodeWithTag(MONO_TAG).performClick()
        compose.waitForIdle()
        assertEquals(listOf(true, false), presses)
    }

    @Test
    fun hiddenWhenTheSoundIsNotStereo() {
        showButton = false
        show()
        compose.onNodeWithTag(MONO_TAG).assertDoesNotExist()
        compose.onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun liveRowStillFitsWithGoLiveMonoSettingsAndClose() {
        live = true
        menuOpen = true
        show()
        compose.onNodeWithText("Go live").assertExists()
        compose.onNodeWithTag(MONO_TAG).assertExists()
        compose.onNodeWithText("Settings").assertExists()
        compose.onNodeWithText("Close").assertExists()
        val go = compose.onNodeWithText("Go live").getUnclippedBoundsInRoot()
        val monoBtn = compose.onNodeWithTag(MONO_TAG).getUnclippedBoundsInRoot()
        val settings = compose.onNodeWithText("Settings").getUnclippedBoundsInRoot()
        val close = compose.onNodeWithText("Close").getUnclippedBoundsInRoot()
        fun inside(name: String, b: androidx.compose.ui.unit.DpRect) {
            assertTrue("$name $b stays inside the panel", b.left >= 0.dp && b.right <= PANEL_WIDTH && b.top >= 0.dp && b.bottom <= PANEL_HEIGHT)
        }
        inside("Go live", go)
        inside("Mono", monoBtn)
        inside("Settings", settings)
        inside("Close", close)
        assertTrue("Mono sits before Settings", monoBtn.right <= settings.left)
    }

    private companion object {
        val PANEL_WIDTH = 1400.dp
        val PANEL_HEIGHT = 820.dp
    }
}
