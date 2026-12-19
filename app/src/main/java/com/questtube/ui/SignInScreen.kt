package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.questtube.state.AppState


/**
 * The sign-in screen (`03-architecture.md` 4.3): the address and the code in large type, no QR code.
 * A second button opens the address in the Quest browser. While no code has arrived it says so; after a
 * failure it shows why and offers to try again.
 */
@Composable
fun SignInScreen(
    state: AppState.SignedOut,
    onOpenBrowser: (String) -> Unit,
    onRetry: () -> Unit,
    /** Saved accounts (id, handle) to go back to instead of signing in (P7-0). */
    savedAccounts: List<Pair<String, String?>> = emptyList(),
    onUseSaved: (String) -> Unit = {},
) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Background) {
            Column(
                Modifier.fillMaxSize().padding(48.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Sign in to YouTube", color = Qt.Text, style = MaterialTheme.typography.headlineLarge)
                val code = state.code
                when {
                    state.error != null -> {
                        Text(state.error, color = Qt.Error, style = MaterialTheme.typography.bodyLarge)
                        QtButton("Try again", onClick = onRetry)
                    }
                    code == null -> {
                        QtSpinner()
                        Text("Getting a code…", color = Qt.Dim, style = MaterialTheme.typography.bodyLarge)
                    }
                    else -> {
                        Text("On your phone or computer, go to", color = Qt.Dim, style = MaterialTheme.typography.bodyLarge)
                        Text(code.verificationUrl.removePrefix("https://"), color = Qt.Text, fontSize = 56.sp)
                        Text("and enter", color = Qt.Dim, style = MaterialTheme.typography.bodyLarge)
                        Text(code.userCode, color = Qt.Text, style = MaterialTheme.typography.displayLarge, fontFamily = FontFamily.Monospace)
                        QtButton("Open in the Quest browser instead", onClick = { onOpenBrowser(code.verificationUrl) })
                    }
                }
                for ((id, handle) in savedAccounts) {
                    QtButton("Use ${handle ?: "a saved account"} instead", onClick = { onUseSaved(id) })
                }
            }
        }
    }
}
