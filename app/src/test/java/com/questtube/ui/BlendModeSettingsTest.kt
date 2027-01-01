package com.questtube.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.questtube.screen.VideoBlend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Issue #56: Blend Mode on Settings, and the softness slider that appears only while it is on. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
class BlendModeSettingsTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var blend by mutableStateOf(false)
    private var amount by mutableFloatStateOf(VideoBlend.DEFAULT_AMOUNT)

    private fun showSettings() = compose.setContent {
        Box(Modifier.size(1600.dp, 900.dp)) {
            SettingsScreen(
                curved = false, onCurved = {}, autoplay = true, onAutoplay = {}, onResetScreen = {},
                blendMode = blend, onBlendMode = { blend = it },
                blendAmount = amount, onBlendAmount = { amount = it },
            )
        }
    }

    @Test fun blendModeStartsOffAndTheSliderIsHidden() {
        showSettings()
        compose.onNodeWithText("Blend Mode").assertIsDisplayed()
        compose.onNodeWithTag(BLEND_SLIDER_TAG).assertDoesNotExist()
        compose.onNodeWithText("Softness").assertDoesNotExist()
    }

    @Test fun turningBlendModeOnShowsTheSlider() {
        showSettings()
        compose.onNodeWithTag(BLEND_SWITCH_TAG).performClick()
        compose.waitForIdle()
        assertTrue(blend)
        compose.onNodeWithTag(BLEND_SLIDER_TAG).assertIsDisplayed()
        compose.onNodeWithText("Softness").assertIsDisplayed()
        compose.onNodeWithText("${Math.round(VideoBlend.DEFAULT_AMOUNT * 100)}%").assertIsDisplayed()
        compose.onNodeWithText("The edges of the picture fade into the room behind it.").assertIsDisplayed()
    }

    @Test fun turningBlendModeOffHidesTheSliderAgain() {
        blend = true
        showSettings()
        compose.onNodeWithTag(BLEND_SLIDER_TAG).assertIsDisplayed()
        compose.onNodeWithTag(BLEND_SWITCH_TAG).performClick()
        compose.waitForIdle()
        assertFalse(blend)
        compose.onNodeWithTag(BLEND_SLIDER_TAG).assertDoesNotExist()
    }

    @Test fun theSoftnessFigureFollowsTheSlider() {
        blend = true
        amount = 0.8f
        showSettings()
        compose.onNodeWithText("80%").assertIsDisplayed()
        amount = 0.2f
        compose.waitForIdle()
        compose.onNodeWithText("20%").assertIsDisplayed()
        assertEquals(0.2f, amount, 0f)
    }
}
