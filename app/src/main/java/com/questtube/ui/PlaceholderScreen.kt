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

private val ScreenBlack = Color(0xFF16161A)

/** Shown on the screen while a video is starting, until its first frame is drawn (then the video panel takes over). */
@Composable
fun PlaceholderScreen() {
    QtTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = ScreenBlack) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text("Loading video…", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
            }
        }
    }
}
