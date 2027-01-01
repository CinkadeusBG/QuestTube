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
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.questtube.scene.EnvironmentCatalog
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
 * Phase 9 (`planning/07-environments.md`, P9-3): the environment icon in the top bar, just before the cog
 * (your word, 19 Dec 2026), and the Environment card on the Settings page.
 */
@RunWith(RobolectricTestRunner::class)
// Real text measuring, so "are these words cut short" means what it would on the headset.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// A screen as large as the biggest panel, so nothing is laid out off a phone-sized test screen.
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
class EnvironmentControlsTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    // ---- The top bar ----

    private val pressed = mutableListOf<String>()

    private fun showTopBar() = compose.setContent {
        // The top panel: 2.6 m by 0.22 m at the SDK's default 500 dp per metre.
        Box(Modifier.size(1300.dp, 110.dp)) {
            TopBar(
                canGoBack = true,
                onBack = { pressed += "back" }, onSearch = { pressed += "search" }, onHome = { pressed += "home" },
                onAccount = { pressed += "account" }, onSettings = { pressed += "settings" },
                onEnvironment = { pressed += "environment" },
            )
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    @Test fun theEnvironmentIconSitsJustBeforeTheCog() {
        showTopBar()
        val left = TopBarTags.inOrder.map { bounds(it).left }
        assertEquals("the icons run left to right in their order: $left", left.sorted(), left)
        val order = TopBarTags.inOrder
        assertEquals(order.indexOf(TopBarTags.SETTINGS) - 1, order.indexOf(TopBarTags.ENVIRONMENT))
        // Issue #29 put the sleep timer between home and the environment.
        assertEquals("search, home, the sleep timer, then the environment", order.indexOf(TopBarTags.HOME) + 2, order.indexOf(TopBarTags.ENVIRONMENT))
    }

    @Test fun everyIconIsInsideThePanelAndNoneOverlap() {
        showTopBar()
        val all = TopBarTags.inOrder.map(::bounds)
        for ((tag, b) in TopBarTags.inOrder.zip(all)) {
            assertTrue("$tag inside the panel: $b", b.left >= 0.dp && b.right <= 1300.dp && b.top >= 0.dp && b.bottom <= 110.dp)
            assertTrue("$tag is a full-size target: $b", b.right - b.left >= Qt.MinTarget && b.bottom - b.top >= Qt.MinTarget)
        }
        for ((a, b) in all.zipWithNext()) assertTrue("no overlap: $a then $b", a.right <= b.left)
    }

    @Test fun theRowStaysCentredSoTheClockAndBatteryKeepTheirRoom() {
        showTopBar()
        val first = bounds(TopBarTags.BACK)
        val last = bounds(TopBarTags.ACCOUNT)
        val centre = (first.left + last.right) / 2
        assertTrue("row centre $centre", centre > 640.dp && centre < 660.dp)
        assertTrue("room left of the row for the clock: ${first.left}", first.left > 250.dp)
        assertTrue("room right of the row for the battery: ${1300.dp - last.right}", 1300.dp - last.right > 250.dp)
    }

    @Test fun pressingTheIconAsksForTheNextEnvironmentAndNothingElse() {
        showTopBar()
        compose.onNodeWithTag(TopBarTags.ENVIRONMENT).performClick()
        compose.onNodeWithTag(TopBarTags.ENVIRONMENT).performClick()
        compose.waitForIdle()
        assertEquals(listOf("environment", "environment"), pressed)
    }

    @Test fun theOtherIconsStillDoTheirOwnJobs() {
        showTopBar()
        for (tag in listOf(TopBarTags.SEARCH, TopBarTags.HOME, TopBarTags.SETTINGS, TopBarTags.ACCOUNT, TopBarTags.BACK)) {
            compose.onNodeWithTag(tag).performClick()
        }
        compose.waitForIdle()
        assertEquals(listOf("search", "home", "settings", "account", "back"), pressed)
    }

    // ---- Settings ----

    private var environment by mutableStateOf(EnvironmentCatalog.VOID)
    private var dim by mutableFloatStateOf(0.6f)
    private val offered = EnvironmentCatalog.offered(debug = false)

    private fun showSettings() = compose.setContent {
        // The screen: 3.2 m by 1.8 m at 500 dp per metre.
        Box(Modifier.size(1600.dp, 900.dp)) {
            SettingsScreen(
                curved = true, onCurved = {}, autoplay = true, onAutoplay = {}, onResetScreen = {},
                environments = offered, environment = environment, onEnvironment = { environment = it },
                environmentDim = dim, onEnvironmentDim = { dim = it },
            )
        }
    }

    @Test fun theCardListsEveryEnvironmentOnOffer() {
        showSettings()
        compose.onNodeWithTag(ENVIRONMENT_CARD_TAG).assertIsDisplayed()
        val card = bounds(ENVIRONMENT_CARD_TAG)
        assertTrue("more than the dark room is on offer", offered.size > 1)
        for (e in offered) {
            compose.onNodeWithText(e.name).assertIsDisplayed()
            val b = bounds(ENVIRONMENT_TAG_PREFIX + e.id)
            assertTrue("${e.id} inside the card: $b in $card", b.left >= card.left && b.right <= card.right && b.top >= card.top && b.bottom <= card.bottom)
            assertTrue("${e.id} is a full-height target", b.bottom - b.top >= Qt.MinTarget)
        }
    }

    @Test fun choosingAnEnvironmentTellsTheApp() {
        showSettings()
        val other = offered.first { it.id != EnvironmentCatalog.VOID }
        compose.onNodeWithTag(ENVIRONMENT_TAG_PREFIX + other.id).performClick()
        compose.waitForIdle()
        assertEquals(other.id, environment)
        compose.onNodeWithTag(ENVIRONMENT_TAG_PREFIX + EnvironmentCatalog.VOID).performClick()
        compose.waitForIdle()
        assertEquals(EnvironmentCatalog.VOID, environment)
    }

    @Test fun theDarkRoomHasNoSkyToDim() {
        showSettings()
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasText("Sky while a video plays")).fetchSemanticsNodes().size)
    }

    @Test fun aBackdropShowsItsBrightnessWhileAVideoPlaysAndTheButtonsMoveItByTenPercent() {
        environment = offered.first { it.id != EnvironmentCatalog.VOID }.id
        showSettings()
        compose.onNodeWithText("Sky while a video plays").assertIsDisplayed()
        compose.onNodeWithText("40%").assertIsDisplayed()
        compose.onNodeWithText("Dimmer").performClick()
        compose.waitForIdle()
        assertEquals(0.7f, dim, 1e-4f)
        compose.onNodeWithText("30%").assertIsDisplayed()
        compose.onNodeWithText("Brighter").performClick()
        compose.onNodeWithText("Brighter").performClick()
        compose.waitForIdle()
        assertEquals(0.5f, dim, 1e-4f)
        compose.onNodeWithText("50%").assertIsDisplayed()
    }

    @Test fun theBrightnessStopsAtOffAndAtFull() {
        environment = offered.first { it.id != EnvironmentCatalog.VOID }.id
        dim = 0.9f
        showSettings()
        compose.onNodeWithText("Dimmer").performClick()
        compose.onNodeWithText("Dimmer").performClick()
        compose.waitForIdle()
        assertEquals(1f, dim, 1e-4f)
        compose.onNodeWithText("Off").assertIsDisplayed()
        repeat(12) { compose.onNodeWithText("Brighter").performClick() }
        compose.waitForIdle()
        assertEquals(0f, dim, 1e-4f)
        compose.onNodeWithText("100%").assertIsDisplayed()
    }

    /** True when the words on screen were cut short or clipped. */
    private fun cutShort(label: String): Boolean {
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText(label).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        // A one-line label is cut short when it ends in an ellipsis, or needs more width than it was given.
        return layouts.first().let { t ->
            (0 until t.lineCount).any(t::isLineEllipsized) ||
                (t.layoutInput.maxLines == 1 && t.multiParagraph.maxIntrinsicWidth > t.layoutInput.constraints.maxWidth)
        }
    }

    @Test fun noWordsOnThePageAreCutShort() {
        environment = offered.first { it.id != EnvironmentCatalog.VOID }.id
        showSettings()
        val card = bounds(ENVIRONMENT_CARD_TAG)
        assertTrue("the card is on the screen: $card", card.left >= 48.dp && card.right <= 1552.dp)
        // With the cards in three columns these were shortened to "Dim…", "Tilt d…" and "Show top nav with progr…".
        val labels = listOf("Dimmer", "Brighter", "Sky while a video plays", "Tilt down", "Tilt up", "Lower", "Raise", "Face down", "Face up",
            "Recenter screen", "Put the floor back", "Curved screen", "Autoplay next video", "Show top nav with progress bar",
            "Blend Mode") + offered.map { it.name }
        for (label in labels) {
            assertTrue("\"$label\" is whole", !cutShort(label))
            val b = compose.onNodeWithText(label).getUnclippedBoundsInRoot()
            assertTrue("$label is on the screen: $b", b.left >= 48.dp && b.right <= 1552.dp)
        }
    }

    @Test fun theEnvironmentCardIsAboveTheFloorCardAndAllOfItShowsWithoutScrolling() {
        environment = offered.first { it.id != EnvironmentCatalog.VOID }.id
        showSettings()
        val card = bounds(ENVIRONMENT_CARD_TAG)
        assertTrue("the whole card is on the first screen: $card", card.top >= 0.dp && card.bottom <= 900.dp)
        assertTrue(card.bottom <= compose.onNodeWithText("Floor").getUnclippedBoundsInRoot().top)
    }
}
