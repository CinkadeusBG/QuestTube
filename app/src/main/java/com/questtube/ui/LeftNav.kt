package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.questtube.state.Page

/** The left panel while browsing: the library pages. The current page's button is disabled. */
@Composable
fun LeftNav(current: Page, onNavigate: (Page) -> Unit) {
    val pages = listOf(
        "Home" to Page.Home, "Subscriptions" to Page.Subscriptions, "Watch later" to Page.WatchLater,
        "History" to Page.History, "Liked" to Page.Liked, "Playlists" to Page.Playlists,
    )
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Panel) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for ((label, page) in pages) {
                    QtButton(label, Modifier.fillMaxWidth(), enabled = page != current) { onNavigate(page) }
                }
            }
        }
    }
}
