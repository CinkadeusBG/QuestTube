package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Settings and the account menu (P4-7): the account and signing out, the screen's shape and position,
 * the floor's glow and reflection (P6-3), and autoplay. Signing out asks once more, since it revokes the sign-in and a stray click is easy at 3 m.
 * [confirmingSignOut] is hoisted so the debug command can drive it.
 */
@Composable
fun SettingsScreen(
    accountHandle: String?,
    curved: Boolean,
    onCurved: (Boolean) -> Unit,
    autoplay: Boolean,
    onAutoplay: (Boolean) -> Unit,
    onResetScreen: () -> Unit,
    floorGlow: Float,
    onFloorGlow: (Float) -> Unit,
    floorReflection: Float,
    onFloorReflection: (Float) -> Unit,
    onFloorDone: () -> Unit,
    confirmingSignOut: MutableState<Boolean>,
    onSignOut: () -> Unit,
) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Background) {
            Column(Modifier.padding(56.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineLarge, color = Qt.Text)

                Section("Account")
                Text("Signed in as ${accountHandle ?: "your account"}", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                if (confirmingSignOut.value) {
                    Text("Sign out of ${accountHandle ?: "this account"} on this headset?", style = MaterialTheme.typography.bodyLarge, color = Qt.Text)
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        QtButton("Sign out", onClick = { confirmingSignOut.value = false; onSignOut() })
                        QtButton("Cancel", onClick = { confirmingSignOut.value = false })
                    }
                } else {
                    QtButton("Sign out…", onClick = { confirmingSignOut.value = true })
                }

                Section("Screen")
                QtButton(if (curved) "Curved screen: on" else "Curved screen: off", onClick = { onCurved(!curved) })
                QtButton("Put the screen back in front of me", onClick = onResetScreen)

                Section("Floor")
                Text("Shows while a video plays.", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                Level("Glow under the screen", floorGlow, onFloorGlow, onFloorDone)
                Level("Reflection", floorReflection, onFloorReflection, onFloorDone)

                Section("Playback")
                QtButton(if (autoplay) "Autoplay next video: on" else "Autoplay next video: off", onClick = { onAutoplay(!autoplay) })
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, color = Qt.Text, modifier = Modifier.padding(top = 16.dp))
}

/** A 0..1 level with its name and percentage; [onDone] when the drag or tap ends, to save it. */
@Composable
private fun Level(name: String, value: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyLarge, color = Qt.Text, modifier = Modifier.width(280.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            modifier = Modifier.width(520.dp),
            colors = SliderDefaults.colors(thumbColor = Qt.Text, activeTrackColor = Qt.Accent, inactiveTrackColor = Qt.Raised),
        )
        Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
    }
}
