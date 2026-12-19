package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.questtube.input.stickScrollable
import com.questtube.scene.FloorAdjust

/**
 * Settings and the account menu (P4-7): the account and signing out, the screen's shape and position,
 * autoplay, and the floor (issue #19). Signing out asks once more, since it revokes the sign-in and a stray
 * click is easy at 3 m. P7-0: a button for each other saved account switches to it at once; "Add another
 * account" keeps this one and asks for a code.
 *
 * Laid out as three cards side by side (19 Dec 2026: the two-column page ran off the bottom once the floor
 * settings came in, and it scrolled only by drag). Everything fits on one screen; if a long list of saved
 * accounts ever makes it taller, the stick scrolls it like any list.
 * [confirmingSignOut] is hoisted so the debug command can drive it.
 */
@Composable
fun SettingsScreen(
    accountHandle: String?,
    otherAccounts: List<Pair<String, String?>>,
    onSwitchAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    curved: Boolean,
    onCurved: (Boolean) -> Unit,
    autoplay: Boolean,
    onAutoplay: (Boolean) -> Unit,
    onResetScreen: () -> Unit,
    /** Issue #19: the floor's height and tilt, for watching lying down. */
    floor: FloorAdjust = FloorAdjust(),
    onFloor: (FloorAdjust) -> Unit = {},
    confirmingSignOut: MutableState<Boolean>,
    onSignOut: () -> Unit,
    onDiagnostics: () -> Unit = {},
) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Background) {
            val scroll = rememberScrollState()
            Column(
                Modifier.fillMaxSize().stickScrollable("settings", scroll).verticalScroll(scroll).padding(48.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                Text("Settings", style = MaterialTheme.typography.headlineLarge, color = Qt.Text)
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    // Left: who you are, and help.
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                        Card("Account", QtIcons.Account) {
                            Note("Signed in as")
                            Text(accountHandle ?: "your account", style = MaterialTheme.typography.titleMedium, color = Qt.Text)
                            if (confirmingSignOut.value) {
                                Text("Sign out of ${accountHandle ?: "this account"} on this headset?",
                                    style = MaterialTheme.typography.bodyLarge, color = Qt.Text)
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    QtButton("Sign out", Modifier.weight(1f), onClick = { confirmingSignOut.value = false; onSignOut() })
                                    QtButton("Cancel", Modifier.weight(1f), onClick = { confirmingSignOut.value = false })
                                }
                            } else {
                                for ((id, handle) in otherAccounts) {
                                    QtButton("Switch to ${handle ?: "a saved account"}", Modifier.fillMaxWidth(), alignStart = true,
                                        icon = QtIcons.Channels, onClick = { onSwitchAccount(id) })
                                }
                                QtButton("Add another account", Modifier.fillMaxWidth(), alignStart = true, onClick = onAddAccount)
                                QtButton("Sign out…", Modifier.fillMaxWidth(), alignStart = true, quiet = true,
                                    onClick = { confirmingSignOut.value = true })
                            }
                        }
                        Card("Help", QtIcons.Help) {
                            QtButton("Is YouTube working?", Modifier.fillMaxWidth(), alignStart = true, onClick = onDiagnostics)
                            Note("Runs the same checks as the bench's doctor.")
                        }
                    }
                    // Middle: the screen and playback.
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                        Card("Screen", QtIcons.Tune) {
                            QtSwitch("Curved screen", curved, Modifier.fillMaxWidth(), onChange = onCurved)
                            QtButton("Recenter screen", Modifier.fillMaxWidth(), alignStart = true,
                                icon = QtIcons.Home, onClick = onResetScreen)
                        }
                        Card("Playback", QtIcons.Play) {
                            QtSwitch("Autoplay next video", autoplay, Modifier.fillMaxWidth(), onChange = onAutoplay)
                        }
                    }
                    // Right: the floor (issue #19). Each press moves it one step, and it moves behind this page.
                    Column(Modifier.weight(1.25f)) {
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
            }
        }
    }
}

/** One group of settings: a rounded card with a heading. */
@Composable
private fun Card(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(Qt.Card).background(Qt.Panel).border(1.dp, Qt.Line, Qt.Card).padding(32.dp),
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
