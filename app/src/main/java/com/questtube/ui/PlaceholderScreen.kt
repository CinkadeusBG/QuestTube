package com.questtube.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

private val ScreenBlack = Color(0xFF16161A)

/** Blank screen. Later phases draw the feed and the video here. */
@Composable
fun PlaceholderScreen() {
    MaterialTheme(colorScheme = darkColorScheme(background = ScreenBlack)) {
        Surface(modifier = Modifier.fillMaxSize(), color = ScreenBlack) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }
}
