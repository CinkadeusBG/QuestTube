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


/** Placeholder content for a panel until its real content arrives later in Phase 3 and in Phase 4. */
@Composable
fun PanelPlaceholder(title: String, lines: List<String> = emptyList()) {
    QtTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Qt.Panel) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, color = Qt.Text, style = MaterialTheme.typography.titleLarge)
                for (line in lines) Text(line, color = Qt.Dim, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
