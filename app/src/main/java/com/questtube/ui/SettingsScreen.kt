package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.dp

/**
 * Settings and the account menu (P4-7): the account and signing out, the screen's shape and position,
 * and autoplay. Signing out asks once more, since it revokes the sign-in and a stray click is easy at 3 m.
 * P7-0: a button for each other saved account switches to it at once; "Add another account" keeps this
 * one and asks for a code.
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
    confirmingSignOut: MutableState<Boolean>,
    onSignOut: () -> Unit,
    onDiagnostics: () -> Unit = {},
) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Background) {
            // Two columns (issue #12): the account on the left, everything else on the right, so the whole page
            // shows at once. It still scrolls if a long list of saved accounts makes it taller than the screen.
            Column(Modifier.verticalScroll(rememberScrollState()).padding(56.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineLarge, color = Qt.Text)
              Row(horizontalArrangement = Arrangement.spacedBy(96.dp)) {
               Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Section("Account")
                Text("Signed in as ${accountHandle ?: "your account"}", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                if (confirmingSignOut.value) {
                    Text("Sign out of ${accountHandle ?: "this account"} on this headset?", style = MaterialTheme.typography.bodyLarge, color = Qt.Text)
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        QtButton("Sign out", onClick = { confirmingSignOut.value = false; onSignOut() })
                        QtButton("Cancel", onClick = { confirmingSignOut.value = false })
                    }
                } else {
                    for ((id, handle) in otherAccounts) {
                        QtButton("Switch to ${handle ?: "a saved account"}", onClick = { onSwitchAccount(id) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        QtButton("Add another account", onClick = onAddAccount)
                        QtButton("Sign out…", onClick = { confirmingSignOut.value = true })
                    }
                }
               }
               Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Section("Screen")
                QtSwitch("Curved screen", curved, onChange = onCurved)
                QtButton("Put the screen back in front of me", onClick = onResetScreen)

                Section("Playback")
                QtSwitch("Autoplay next video", autoplay, onChange = onAutoplay)

                Section("Help")
                QtButton("Diagnostics: is YouTube working?", onClick = onDiagnostics)
               }
              }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, color = Qt.Text, modifier = Modifier.padding(top = 16.dp))
}
