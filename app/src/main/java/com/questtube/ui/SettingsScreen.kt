package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.questtube.input.stickScrollable
import com.questtube.scene.EnvironmentCatalog
import com.questtube.scene.EnvironmentSpec
import com.questtube.scene.FloorAdjust
import com.questtube.screen.RigPose

/**
 * The account page (P4-7, P7-0; split from Settings on 19 Dec 2026, "the account page is a jumbled mess"):
 * who is signed in, switching to another saved account, adding one, and signing out, which asks once more
 * since it revokes the sign-in and a stray click is easy at 3 m. Help sits beside it, and the app's version
 * (issue #24) at the foot of the account card. [confirmingSignOut] is hoisted so the debug command can drive it.
 */
@Composable
fun AccountScreen(
    accountHandle: String?,
    otherAccounts: List<Pair<String, String?>>,
    onSwitchAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    confirmingSignOut: MutableState<Boolean>,
    onSignOut: () -> Unit,
    onDiagnostics: () -> Unit = {},
    /** Issue #24: "v1", shown small at the foot of the account card. */
    version: String = "",
    /** Issue #43: drawn over a playing video, as Settings is (issue #30). */
    overVideo: Boolean = false,
) = Page("Account", "account", if (overVideo) OverVideo else Qt.Background) {
    Card("Signed in", QtIcons.Account, Modifier.weight(1.3f)) {
        Text(accountHandle ?: "your account", style = MaterialTheme.typography.titleLarge, color = Qt.Text)
        if (confirmingSignOut.value) {
            Text("Sign out of ${accountHandle ?: "this account"} on this headset?",
                style = MaterialTheme.typography.bodyLarge, color = Qt.Text)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                QtButton("Sign out", Modifier.weight(1f), onClick = { confirmingSignOut.value = false; onSignOut() })
                QtButton("Cancel", Modifier.weight(1f), onClick = { confirmingSignOut.value = false })
            }
        } else {
            if (otherAccounts.isNotEmpty()) Note("Other accounts on this headset")
            for ((id, handle) in otherAccounts) {
                QtButton("Switch to ${handle ?: "a saved account"}", Modifier.fillMaxWidth(), alignStart = true,
                    icon = QtIcons.Channels, onClick = { onSwitchAccount(id) })
            }
            QtButton("Add another account", Modifier.fillMaxWidth(), alignStart = true, onClick = onAddAccount)
            QtButton("Sign out…", Modifier.fillMaxWidth(), alignStart = true, quiet = true,
                onClick = { confirmingSignOut.value = true })
        }
        // Issue #24: the version, discreetly.
        Text(version, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim.copy(alpha = 0.6f),
            modifier = Modifier.align(Alignment.End))
    }
    Card("Help", QtIcons.Help, Modifier.weight(1f)) {
        QtButton("Is YouTube working?", Modifier.fillMaxWidth(), alignStart = true, onClick = onDiagnostics)
        Note("Runs the same checks as the bench's doctor.")
    }
}

/**
 * Settings (P4-7, issue #19, issue #26, Phase 9): the screen and playback on the left, the environment and the floor on the right. The page
 * scrolls, by drag or by the stick ("settings"), whenever it is taller than the screen.
 *
 * With [overVideo] it is drawn over a playing video (issue #30): the page is see-through round its cards, and
 * the video plays on behind them.
 */
@Composable
fun SettingsScreen(
    curved: Boolean,
    onCurved: (Boolean) -> Unit,
    autoplay: Boolean,
    onAutoplay: (Boolean) -> Unit,
    onResetScreen: () -> Unit,
    /** Issue #19: the floor's height and tilt, for watching lying down. */
    floor: FloorAdjust = FloorAdjust(),
    onFloor: (FloorAdjust) -> Unit = {},
    /** Issue #26: show the top bar whenever the progress bar shows. */
    topWithTransport: Boolean = false,
    onTopWithTransport: (Boolean) -> Unit = {},
    /** Phase 9: the environments on offer, the one chosen, and how far a playing video dims its sky (0..1). */
    environments: List<EnvironmentSpec> = emptyList(),
    environment: String = EnvironmentCatalog.VOID,
    onEnvironment: (String) -> Unit = {},
    environmentDim: Float = 0f,
    onEnvironmentDim: (Float) -> Unit = {},
    /** Issue #32: the screen's tilt from facing you, degrees; positive turns its face up. */
    screenTilt: Float = 0f,
    onScreenTilt: (Float) -> Unit = {},
    /** Issue #45: the controllers and hands fade from view once they are left alone. */
    hideControllers: Boolean = true,
    onHideControllers: (Boolean) -> Unit = {},
    /** Issue #56: the video's edges fade into the room. The slider shows only while this is on. */
    blendMode: Boolean = false,
    onBlendMode: (Boolean) -> Unit = {},
    blendAmount: Float = com.questtube.screen.VideoBlend.DEFAULT_AMOUNT,
    onBlendAmount: (Float) -> Unit = {},
    onBlendAmountDone: () -> Unit = {},
    /** Issue #30: drawn over a playing video. */
    overVideo: Boolean = false,
) = Page("Settings", "settings", if (overVideo) OverVideo else Qt.Background) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(32.dp)) {
        Card("Screen", QtIcons.Tune) {
            QtSwitch("Curved screen", curved, Modifier.fillMaxWidth(), onChange = onCurved)
            QtButton("Recenter screen", Modifier.fillMaxWidth(), alignStart = true, icon = QtIcons.Home, onClick = onResetScreen)
            // Issue #32. The screen faces your head by itself; this is for taste, or a pillow.
            Note("The screen turns to face you when you move or recenter it.")
            val tilt = Math.round(screenTilt)
            Stepper("Screen tilt", if (tilt == 0) "Facing you" else "${kotlin.math.abs(tilt)}° ${if (tilt > 0) "up" else "down"}",
                "Face down", QtIcons.Down, { onScreenTilt(screenTilt - RigPose.TILT_STEP) },
                "Face up", QtIcons.Up, { onScreenTilt(screenTilt + RigPose.TILT_STEP) })
            // Issue #56: soften the video's edges into the room. The slider is only there while it is on.
            QtSwitch("Blend Mode", blendMode, Modifier.fillMaxWidth().testTag(BLEND_SWITCH_TAG), onChange = onBlendMode)
            if (blendMode) {
                Note("The edges of the picture fade into the room behind it.")
                BlendSlider(blendAmount, onBlendAmount, onBlendAmountDone)
            }
        }
        Card("Playback", QtIcons.Play) {
            QtSwitch("Autoplay next video", autoplay, Modifier.fillMaxWidth(), onChange = onAutoplay)
            QtSwitch("Show top nav with progress bar", topWithTransport, Modifier.fillMaxWidth(), onChange = onTopWithTransport)
        }
        // Issue #45: the controller in your hand need not sit in front of the film.
        Card("Controllers", QtIcons.Tune) {
            QtSwitch("Hide controllers when not in use", hideControllers, Modifier.fillMaxWidth(), onChange = onHideControllers)
            Note("They go after ${com.questtube.input.ControllerIdle.IDLE_MS / 1000} seconds still, and come back when you move one or press a button.")
        }
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(32.dp)) {
        // The environment (Phase 9): what is around the screen. The top bar's icon steps through the same list.
        // Two columns of cards, not three: with three the buttons' words were cut short (seen 19 Dec 2026).
        if (environments.size > 1) Card("Environment", QtIcons.Environment, Modifier.testTag(ENVIRONMENT_CARD_TAG)) {
            for (pair in environments.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (e in pair) {
                        QtButton(e.name, Modifier.weight(1f).testTag(ENVIRONMENT_TAG_PREFIX + e.id), alignStart = true,
                            selected = e.id == environment, onClick = { onEnvironment(e.id) })
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (environment != EnvironmentCatalog.VOID) {
                // The sky's brightness while a video is on the screen, as a share of its own.
                val sky = Math.round((1f - environmentDim) * 10f)
                Stepper("Sky while a video plays", if (sky == 0) "Off" else "${sky * 10}%",
                    "Dimmer", QtIcons.Down, { onEnvironmentDim(1f - (sky - 1).coerceIn(0, 10) / 10f) },
                    "Brighter", QtIcons.Up, { onEnvironmentDim(1f - (sky + 1).coerceIn(0, 10) / 10f) })
            }
        }
        // The floor (issue #19). Each press moves it one step, and it moves behind this page.
        Card("Floor", QtIcons.Floor) {
            Note("For watching lying down. The floor moves behind this page as you press. Tilt up raises the far side.")
            Stepper("Height", floor.heightLabel,
                "Lower", QtIcons.Down, { onFloor(floor.raised(-1)) },
                "Raise", QtIcons.Up, { onFloor(floor.raised(1)) })
            Stepper("Tilt", floor.tiltLabel,
                "Tilt down", QtIcons.Down, { onFloor(floor.tilted(-1)) },
                "Tilt up", QtIcons.Up, { onFloor(floor.tilted(1)) })
            QtButton("Put the floor back", Modifier.fillMaxWidth(), enabled = !floor.isLevel,
                icon = QtIcons.Refresh, onClick = { onFloor(FloorAdjust()) })
        }
    }
}

const val ENVIRONMENT_CARD_TAG = "settings-environment"
/** Followed by the environment's id: one button for each. */
const val ENVIRONMENT_TAG_PREFIX = "settings-environment-"
const val BLEND_SWITCH_TAG = "settings-blend"
const val BLEND_SLIDER_TAG = "settings-blend-slider"

/** What Settings and Account paint behind their cards over a playing video (issues #30, #43): enough to read the heading by. */
private val OverVideo = Color.Black.copy(alpha = Qt.overVideoAlpha(0.5f))

/** A titled page of cards side by side. It scrolls, by drag or by the stick ([scrollName]), when it runs long. */
@Composable
private fun Page(title: String, scrollName: String, background: Color = Qt.Background, cards: @Composable RowScope.() -> Unit) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = background) {
            val scroll = rememberScrollState()
            Column(
                Modifier.fillMaxSize().stickScrollable(scrollName, scroll).verticalScroll(scroll).padding(48.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = Qt.Text)
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.Top, content = cards)
            }
        }
    }
}

/** One group of settings: a rounded card with a heading. */
@Composable
private fun Card(title: String, icon: ImageVector, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(Qt.Card).background(Qt.Panel).border(1.dp, Qt.Line, Qt.Card).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            QtIcon(icon, size = 32.dp, tint = Qt.Dim)
            Spacer(Modifier.padding(start = 14.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, color = Qt.Text)
        }
        content()
    }
}

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)

/** Issue #56: how far the video's edges fade. Shown only while Blend Mode is on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlendSlider(value: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val colors = SliderDefaults.colors(thumbColor = Qt.Text, activeTrackColor = Qt.Accent, inactiveTrackColor = Qt.Raised)
    Column(Modifier.fillMaxWidth().testTag(BLEND_SLIDER_TAG), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Softness", style = MaterialTheme.typography.bodyLarge, color = Qt.Text, modifier = Modifier.weight(1f))
            Text("${Math.round(value * 100)}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Qt.Text)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            colors = colors,
            track = { SliderDefaults.Track(it, colors = colors, drawStopIndicator = null) },
        )
    }
}

/** A setting moved in steps: its name and value on one line, a button each way under it. */
@Composable
private fun Stepper(
    name: String, value: String,
    less: String, lessIcon: ImageVector, onLess: () -> Unit,
    more: String, moreIcon: ImageVector, onMore: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = Qt.Text, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Qt.Text)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            QtButton(less, Modifier.weight(1f), icon = lessIcon, onClick = onLess)
            QtButton(more, Modifier.weight(1f), icon = moreIcon, onClick = onMore)
        }
    }
}
