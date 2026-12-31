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
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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

/** Issue #52: the Mono button on the progress bar. */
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
    private var last: Boolean? = null
    private var live by mutableStateOf(false)
    private var menuOpen by mutableStateOf(false)
    private var showButton by mutableStateOf(true)

    private fun show() = compose.setContent {
        Box(Modifier.size(PANEL_WIDTH, PANEL_HEIGHT)) {
            TransportBar(
                read = {
                    if (live) TransportSnapshot(positionMs = 60_000, durationMs = 180_000, bufferedMs = 0, playing = true, live = true, behindMs = 45_000)
                    else TransportSnapshot(positionMs = 60_000, durationMs = 1_818_000, bufferedMs = 0, playing = true)
                },
                onSeekTo = {},
                settings = PlayerSettings(emptyList(), null, 1f, false, {}, {}, {}),
                menuOpen = menuOpen,
                onMenu = { menuOpen = it },
                title = "A walk round the harbour",
                mono = mono,
                onMono = if (showButton) ({ mono = it; last = it }) else null,
            )
        }
    }

    @Test
    fun theButtonIsThereAndAPressTurnsMonoOn() {
        show()
        compose.onNodeWithTag(MONO_BUTTON_TAG).assertExists()
        compose.onNodeWithText("Mono").assertDoesNotExist()
        compose.onNodeWithTag(MONO_BUTTON_TAG).assertIsNotSelected()
        val bounds = compose.onNodeWithTag(MONO_BUTTON_TAG).getUnclippedBoundsInRoot()
        assertEquals("icon button is square", bounds.bottom - bounds.top, bounds.right - bounds.left)
        compose.onNodeWithTag(MONO_BUTTON_TAG).performClick()
        compose.waitForIdle()
        assertEquals(true, last)
        compose.onNodeWithTag(MONO_BUTTON_TAG).assertIsSelected()
    }

    @Test
    fun aSecondPressTurnsMonoOff() {
        mono = true
        show()
        compose.onNodeWithTag(MONO_BUTTON_TAG).assertIsSelected()
        compose.onNodeWithTag(MONO_BUTTON_TAG).performClick()
        compose.waitForIdle()
        assertEquals(false, last)
        compose.onNodeWithTag(MONO_BUTTON_TAG).assertIsNotSelected()
    }

    @Test
    fun theButtonIsHiddenWhenMonoIsNotOffered() {
        showButton = false
        show()
        compose.onNodeWithTag(MONO_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun theButtonSitsBeforeSettingsAndDoesNotJumpWhenTheMenuOpens() {
        show()
        val before = compose.onNodeWithTag(MONO_BUTTON_TAG).getUnclippedBoundsInRoot()
        val settings = compose.onNodeWithText("Settings").getUnclippedBoundsInRoot()
        assertTrue("Mono is left of Settings", before.right <= settings.left)
        menuOpen = true
        compose.waitForIdle()
        val after = compose.onNodeWithTag(MONO_BUTTON_TAG).getUnclippedBoundsInRoot()
        val settingsAfter = compose.onNodeWithText("Settings").getUnclippedBoundsInRoot()
        // Close appears after Settings, so the right-hand cluster shifts left together. Mono stays
        // immediately before Settings, with the same gap.
        assertEquals("the gap to Settings stays", settings.left - before.right, settingsAfter.left - after.right)
        assertTrue("Mono is still left of Settings", after.right <= settingsAfter.left)
        compose.onNodeWithText("Close").assertExists()
    }

    @Test
    fun liveWithGoLiveMonoSettingsAndCloseStillFits() {
        live = true
        menuOpen = true
        show()
        val goLive = compose.onNodeWithText("Go live").getUnclippedBoundsInRoot()
        val monoBtn = compose.onNodeWithTag(MONO_BUTTON_TAG).getUnclippedBoundsInRoot()
        val settings = compose.onNodeWithText("Settings").getUnclippedBoundsInRoot()
        val close = compose.onNodeWithText("Close").getUnclippedBoundsInRoot()
        for ((name, b) in listOf("Go live" to goLive, "Mono" to monoBtn, "Settings" to settings, "Close" to close)) {
            assertTrue("$name left $b", b.left >= 0.dp)
            assertTrue("$name right $b", b.right <= PANEL_WIDTH)
        }
        assertTrue(goLive.right <= monoBtn.left)
        assertTrue(monoBtn.right <= settings.left)
        assertTrue(settings.right <= close.left)
    }

    private companion object {
        val PANEL_WIDTH = 1400.dp
        val PANEL_HEIGHT = 820.dp
    }
}
