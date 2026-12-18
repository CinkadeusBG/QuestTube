package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Settings, as far as Phase 3 goes: the account, putting the screen back, signing out. */
@Composable
fun SettingsScreen(accountHandle: String?, curved: Boolean, onCurved: (Boolean) -> Unit, onResetScreen: () -> Unit, onSignOut: () -> Unit) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Background) {
            Column(Modifier.padding(56.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineLarge, color = Qt.Text)
                Text("Signed in as ${accountHandle ?: "your account"}", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                QtButton(if (curved) "Curved screen: on" else "Curved screen: off", onClick = { onCurved(!curved) })
                QtButton("Put the screen back in front of me", onClick = onResetScreen)
                QtButton("Sign out", onClick = onSignOut)
            }
        }
    }
}
