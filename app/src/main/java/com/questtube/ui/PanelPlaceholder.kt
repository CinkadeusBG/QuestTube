package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PanelGrey = Color(0xFF1E1E24)

/** Placeholder content for a panel until its real content arrives later in Phase 3 and in Phase 4. */
@Composable
fun PanelPlaceholder(title: String, lines: List<String> = emptyList()) {
    MaterialTheme(colorScheme = darkColorScheme(background = PanelGrey)) {
        Surface(modifier = Modifier.fillMaxSize(), color = PanelGrey) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, color = Color.White, fontSize = 40.sp)
                for (line in lines) Text(line, color = Color(0xFFB0B0B8), fontSize = 28.sp)
            }
        }
    }
}
