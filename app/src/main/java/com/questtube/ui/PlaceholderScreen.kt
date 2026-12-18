package com.questtube.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ScreenBlack = Color(0xFF16161A)

/** Shown on the screen while a video is starting, until its first frame is drawn (then the video panel takes over). */
@Composable
fun PlaceholderScreen(problem: String? = null, waiting: String? = null, onRetry: () -> Unit = {}, onNext: (() -> Unit)? = null) {
    QtTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = ScreenBlack) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                if (problem == null) {
                    Text(waiting ?: "Loading video…", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                } else {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
                    ) {
                        Text(problem, style = MaterialTheme.typography.titleLarge, color = Qt.Text)
                        androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)) {
                            QtButton("Try again", onClick = onRetry)
                            if (onNext != null) QtButton("Play next", onClick = onNext)
                        }
                    }
                }
            }
        }
    }
}
