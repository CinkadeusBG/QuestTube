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

private val Background = Color(0xFF16161A)
private val Dim = Color(0xFFB0B0B8)

/**
 * The sign-in screen (`03-architecture.md` 4.3): the address and the code in large type, no QR code.
 * A second button opens the address in the Quest browser. While no code has arrived it says so; after a
 * failure it shows why and offers to try again.
 */
@Composable
fun SignInScreen(state: AppState.SignedOut, onOpenBrowser: (String) -> Unit, onRetry: () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(background = Background)) {
        Surface(Modifier.fillMaxSize(), color = Background) {
            Column(
                Modifier.fillMaxSize().padding(48.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Sign in to YouTube", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.SemiBold)
                val code = state.code
                when {
                    state.error != null -> {
                        Text(state.error, color = Color(0xFFFF8A80), fontSize = 36.sp)
                        Button(onClick = onRetry) { Text("Try again", fontSize = 32.sp, modifier = Modifier.padding(12.dp)) }
                    }
                    code == null -> Text("Getting a code…", color = Dim, fontSize = 36.sp)
                    else -> {
                        Text("On your phone or computer, go to", color = Dim, fontSize = 34.sp)
                        Text(code.verificationUrl.removePrefix("https://"), color = Color.White, fontSize = 56.sp)
                        Text("and enter", color = Dim, fontSize = 34.sp)
                        Text(code.userCode, color = Color.White, fontSize = 110.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { onOpenBrowser(code.verificationUrl) }) {
                            Text("Open in the Quest browser instead", fontSize = 28.sp, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}
