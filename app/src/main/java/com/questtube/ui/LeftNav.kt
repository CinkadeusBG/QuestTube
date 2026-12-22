package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.questtube.state.Page

/**
 * The left panel while browsing: the library pages, then the media servers on the local network. The current
 * page is marked; a playlist counts as Playlists and a server's folder as Network.
 */
@Composable
fun LeftNav(current: Page, onNavigate: (Page) -> Unit) {
    val pages = listOf(
        Triple("Home", QtIcons.Home, Page.Home),
        Triple("Shorts", QtIcons.Shorts, Page.Shorts),
        Triple("Subscriptions", QtIcons.Subscriptions, Page.Subscriptions),
        Triple("Channels", QtIcons.Channels, Page.Channels),
        Triple("Watch later", QtIcons.Clock, Page.WatchLater),
        Triple("History", QtIcons.History, Page.History),
        Triple("Liked", QtIcons.ThumbUp, Page.Liked),
        Triple("Playlists", QtIcons.Playlists, Page.Playlists),
        Triple("Network", QtIcons.Network, Page.Network),
    )
    QtTheme {
        QtCard {
            Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((label, icon, page) in pages) {
                    val here = page == current || (page == Page.Playlists && current is Page.Playlist) ||
                        (page == Page.Network && current is Page.NetworkFolder)
                    QtButton(label, Modifier.fillMaxWidth(), selected = here, icon = icon, alignStart = true, quiet = true) { onNavigate(page) }
                }
            }
        }
    }
}
