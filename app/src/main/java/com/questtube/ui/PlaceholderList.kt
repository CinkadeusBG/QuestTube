package com.questtube.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.questtube.input.stickScrollable

/**
 * A long list of numbered rows standing in for a page until Phase 4, so scrolling (stick and trigger-drag)
 * and D6 can be tried now. The list is named "screen" for the debug `hover` command.
 */
@Composable
fun PlaceholderList(title: String, state: LazyListState) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = LocalPageBackground.current) {
            Column(Modifier.padding(40.dp)) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = Qt.Text)
                LazyColumn(Modifier.fillMaxSize().stickScrollable("screen", state), state = state) {
                    items(80) { i ->
                        Text("Row ${i + 1}", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp))
                    }
                }
            }
        }
    }
}
