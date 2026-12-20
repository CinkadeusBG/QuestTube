package com.questtube.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.questtube.screen.PanelFade
import com.questtube.screen.PanelId
import com.questtube.screen.RigPose
import com.questtube.state.SleepTimer
import org.junit.After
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
 * Issue #29: the sleep timer's icon and countdown in the top bar, and its dialog. Issue #32: the Screen tilt
 * setting. Laid out at the panels' real sizes, as [EnvironmentControlsTest] does.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
class SleepTimerControlsTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @After fun hideThePanels() = PanelFade.publish(emptySet())

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    // ---- The top bar ----

    private val pressed = mutableListOf<String>()
    private var timer by mutableStateOf(SleepTimer())
    private var now = 0L

    private fun showTopBar() = compose.setContent {
        Box(Modifier.size(1300.dp, 110.dp)) {
            TopBar(
                canGoBack = true,
                onBack = { pressed += "back" }, onSearch = { pressed += "search" }, onHome = { pressed += "home" },
                onAccount = { pressed += "account" }, onSettings = { pressed += "settings" },
                onEnvironment = { pressed += "environment" },
                sleep = timer, onSleep = { pressed += "sleep" }, clock = { now },
            )
        }
    }

    @Test fun theTimerIconSitsJustBeforeTheEnvironmentIcon() {
        showTopBar()
        val order = TopBarTags.inOrder
        assertEquals(order.indexOf(TopBarTags.ENVIRONMENT) - 1, order.indexOf(TopBarTags.SLEEP))
        val timerIcon = bounds(TopBarTags.SLEEP); val env = bounds(TopBarTags.ENVIRONMENT); val home = bounds(TopBarTags.HOME)
        assertTrue("home, then the timer, then the environment", home.right <= timerIcon.left && timerIcon.right <= env.left)
        assertTrue("a full-size target: $timerIcon", timerIcon.right - timerIcon.left >= Qt.MinTarget && timerIcon.bottom - timerIcon.top >= Qt.MinTarget)
    }

    @Test fun pressingTheTimerIconAsksForTheTimerAndNothingElse() {
        showTopBar()
        compose.onNodeWithTag(TopBarTags.SLEEP).performClick()
        compose.waitForIdle()
        assertEquals(listOf("sleep"), pressed)
    }

    @Test fun withTheTimerOffNothingShowsUnderTheClock() {
        showTopBar()
        assertEquals(0, compose.onAllNodesWithTag(TopBarTags.SLEEP_LEFT).fetchSemanticsNodes().size)
    }

    @Test fun aRunningTimerShowsItsTimeLeftUnderTheClockInsideThePanel() {
        timer = SleepTimer().start(30, nowMs = 0)
        now = 61_000
        showTopBar()
        compose.onNodeWithText("28:59").assertIsDisplayed()
        val left = bounds(TopBarTags.SLEEP_LEFT)
        assertTrue("inside the panel: $left", left.left >= 0.dp && left.top >= 0.dp && left.bottom <= 110.dp)
        assertTrue("left of the icons, where the clock is: $left", left.right <= bounds(TopBarTags.BACK).left)
        assertTrue("under the clock, so in the panel's lower half: $left", left.top >= 40.dp)
    }

    @Test fun theCountdownMovesWhileTheBarIsOnShow() {
        PanelFade.publish(setOf(PanelId.TOP))
        timer = SleepTimer().start(30, nowMs = 0)
        showTopBar()
        compose.onNodeWithText("30:00").assertIsDisplayed()
        now = 5_000
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("29:55").assertIsDisplayed()
    }

    @Test fun goingOffItReadsZeroAndTheIconStillTakesThePress() {
        timer = SleepTimer().start(5, nowMs = 0).tick(5 * 60_000L)
        now = 5 * 60_000L + 3_000
        showTopBar()
        compose.onNodeWithText("0:00").assertIsDisplayed()
        compose.onNodeWithTag(TopBarTags.SLEEP).performClick()
        assertEquals(listOf("sleep"), pressed)
        // Cancelled, the countdown goes.
        timer = timer.cancel()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithTag(TopBarTags.SLEEP_LEFT).fetchSemanticsNodes().size)
    }

    // ---- The dialog ----

    private var minutes by mutableIntStateOf(30)

    private fun showDialog() = compose.setContent {
        // The screen: 3.2 m by 1.8 m at 500 dp per metre.
        Box(Modifier.size(1600.dp, 900.dp)) {
            SleepTimerDialog(
                minutes = minutes, onMinutes = { minutes = it }, timer = timer,
                onStart = { pressed += "start $minutes" }, onCancel = { pressed += "cancel" }, onClose = { pressed += "close" },
                clock = { now },
            )
        }
    }

    @Test fun theDialogAsksForMinutesWithStartAndCancel() {
        showDialog()
        compose.onNodeWithText("Time in minutes").assertIsDisplayed()
        compose.onNodeWithTag(SleepDialogTags.MINUTES, useUnmergedTree = true).assertTextEquals("30")
        compose.onNodeWithText("Start").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        val card = bounds(SleepDialogTags.CARD)
        assertTrue("the card is on the screen: $card", card.left >= 0.dp && card.top >= 0.dp && card.right <= 1600.dp && card.bottom <= 900.dp)
        for (tag in listOf(SleepDialogTags.MORE, SleepDialogTags.LESS, SleepDialogTags.START, SleepDialogTags.CANCEL, SleepDialogTags.CLOSE)) {
            val b = bounds(tag)
            assertTrue("$tag is a full-size target inside the card: $b", b.right - b.left >= Qt.MinTarget && b.bottom - b.top >= Qt.MinTarget &&
                b.left >= card.left && b.right <= card.right && b.top >= card.top && b.bottom <= card.bottom)
        }
    }

    @Test fun theSpinnerButtonsMoveTheTimeByFive() {
        showDialog()
        compose.onNodeWithTag(SleepDialogTags.MORE).performClick()
        compose.onNodeWithTag(SleepDialogTags.MINUTES, useUnmergedTree = true).assertTextEquals("35")
        repeat(3) { compose.onNodeWithTag(SleepDialogTags.LESS).performClick() }
        compose.onNodeWithTag(SleepDialogTags.MINUTES, useUnmergedTree = true).assertTextEquals("20")
        repeat(10) { compose.onNodeWithTag(SleepDialogTags.LESS).performClick() }
        compose.onNodeWithTag(SleepDialogTags.MINUTES, useUnmergedTree = true).assertTextEquals("${SleepTimer.MIN_MINUTES}")
        assertEquals("the spinner starts nothing by itself", emptyList<String>(), pressed)
    }

    @Test fun startStartsWithTheTimeShownAndCancelCancels() {
        showDialog()
        compose.onNodeWithTag(SleepDialogTags.LESS).performClick()
        compose.onNodeWithTag(SleepDialogTags.START).performClick()
        compose.onNodeWithTag(SleepDialogTags.CANCEL).performClick()
        assertEquals(listOf("start 25", "cancel"), pressed)
    }

    @Test fun closingOrPressingOutsideTheCardChangesNothing() {
        showDialog()
        compose.onNodeWithTag(SleepDialogTags.CLOSE).performClick()
        compose.onRoot().performTouchInput { click(Offset(40f, 40f)) }
        assertEquals(listOf("close", "close"), pressed)
        // A press on the card itself, away from its buttons, stays on the card.
        compose.onNodeWithText("Time in minutes").performTouchInput { click() }
        assertEquals(listOf("close", "close"), pressed)
    }

    @Test fun whileCountingDownTheDialogSaysHowLongIsLeftAndOffersToCancelTheTimer() {
        timer = SleepTimer().start(30, nowMs = 0)
        now = 10 * 60_000L
        showDialog()
        compose.onNodeWithTag(SleepDialogTags.LEFT, useUnmergedTree = true).assertTextEquals("Counting down: 20:00 left.")
        compose.onNodeWithText("Cancel timer").assertIsDisplayed()
        // A new time can be entered and started.
        compose.onNodeWithTag(SleepDialogTags.MORE).performClick()
        compose.onNodeWithTag(SleepDialogTags.START).performClick()
        assertEquals(listOf("start 35"), pressed)
    }

    @Test fun noWordsInTheDialogAreCutShort() {
        timer = SleepTimer().start(240, nowMs = 0)
        minutes = 240
        showDialog()
        for (label in listOf("Sleep timer", "Time in minutes", "240", "Start", "Cancel timer", "Counting down: 4:00:00 left.")) {
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithText(label).fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            assertTrue("\"$label\" was laid out", layouts.isNotEmpty())
            assertTrue("\"$label\" is whole", layouts.none { t ->
                (0 until t.lineCount).any(t::isLineEllipsized) ||
                    (t.layoutInput.maxLines == 1 && t.multiParagraph.maxIntrinsicWidth > t.layoutInput.constraints.maxWidth)
            })
        }
    }

    @Test fun aScrimOverTheVideoIsMadeAsDarkToTheEyeAsOneOverAPage() {
        // The headset blends in linear light: what is left of the picture is (1 - alpha)^(1/2.2) to the eye.
        fun left(alpha: Float) = Math.pow(1.0 - alpha, 1 / 2.2).toFloat()
        assertEquals(0.4f, left(Qt.overVideoAlpha(0.6f)), 1e-3f)
        assertEquals(0.5f, left(Qt.overVideoAlpha(0.5f)), 1e-3f)
        assertEquals("as measured on the headset: plain 60% black leaves about 65%", 0.66f, left(0.6f), 0.01f)
        assertEquals(0f, Qt.overVideoAlpha(0f), 1e-6f)
        assertEquals(1f, Qt.overVideoAlpha(1f), 1e-6f)
    }

    // ---- Issue #32: Settings, Screen tilt ----

    private var tilt by mutableFloatStateOf(0f)

    private fun showSettings(overVideo: Boolean = false) = compose.setContent {
        Box(Modifier.size(1600.dp, 900.dp)) {
            SettingsScreen(
                curved = true, onCurved = {}, autoplay = true, onAutoplay = {}, onResetScreen = { pressed += "recenter" },
                screenTilt = tilt, onScreenTilt = { tilt = RigPose.DEFAULT.withTilt(it).tiltDegrees }, overVideo = overVideo,
            )
        }
    }

    @Test fun theScreenCardHasATiltThatStartsFacingYou() {
        showSettings()
        compose.onNodeWithText("Screen tilt").assertIsDisplayed()
        compose.onNodeWithText("Facing you").assertIsDisplayed()
        compose.onNodeWithText("The screen turns to face you when you move or recenter it.").assertIsDisplayed()
    }

    @Test fun theTiltButtonsStepItUpAndDownAndStopAtTheEnds() {
        showSettings()
        compose.onNodeWithText("Face up").performClick()
        compose.onNodeWithText("2° up").assertIsDisplayed()
        repeat(3) { compose.onNodeWithText("Face down").performClick() }
        compose.onNodeWithText("4° down").assertIsDisplayed()
        repeat(40) { compose.onNodeWithText("Face down").performClick() }
        compose.onNodeWithText("${RigPose.MAX_TILT.toInt()}° down").assertIsDisplayed()
        assertEquals(-RigPose.MAX_TILT, tilt, 1e-4f)
    }

    @Test fun overAVideoTheSamePageAndControlsShow() {
        showSettings(overVideo = true)
        compose.onNodeWithText("Screen tilt").assertIsDisplayed()
        compose.onNodeWithText("Recenter screen").performClick()
        assertEquals(listOf("recenter"), pressed)
    }
}
