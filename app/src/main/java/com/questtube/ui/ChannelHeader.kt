package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.questtube.input.stickScrollable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.questtube.youtube.feeds.ChannelPage
import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.PlaylistItem

/**
 * A channel's header (BRW-3): avatar, name, handle and subscribers, then the channel's playlists in a row
 * you scroll sideways with the stick's left/right while pointing at it. Its uploads follow, in the grid below.
 */
@Composable
fun ChannelHeader(channel: ChannelPage, onSelect: (FeedItem) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(channel.avatarUrl, null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(160.dp).clip(CircleShape).background(Qt.Panel))
            Spacer(Modifier.width(36.dp))
            Column {
                Text(channel.title ?: "Channel", style = MaterialTheme.typography.headlineLarge, color = Qt.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val line = listOfNotNull(channel.handle, channel.subscribers).joinToString(" · ")
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
            }
        }
        val playlists = channelPlaylists(channel)
        if (playlists.isNotEmpty()) {
            Spacer(Modifier.height(40.dp))
            Text("Playlists", style = MaterialTheme.typography.titleLarge, color = Qt.Text)
            Spacer(Modifier.height(16.dp))
            // Stick left/right scrolls the row while the pointer is on it (it showed only 3.7 tiles and could
            // not be scrolled: QA, 19 Dec 2026). Forward/back still scrolls the page.
            val row = rememberLazyListState()
            LazyRow(Modifier.stickScrollable("playlists", row, sideways = true), state = row,
                horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                items(playlists, key = { it.id }) { p -> Column(Modifier.width(420.dp)) { FeedTile(p) { onSelect(p) } } }
            }
        }
        Spacer(Modifier.height(40.dp))
        Text("Videos", style = MaterialTheme.typography.titleLarge, color = Qt.Text)
    }
}

/** Every playlist on the channel's shelves, once each. */
fun channelPlaylists(channel: ChannelPage): List<PlaylistItem> =
    channel.shelves.flatMap { it.items }.filterIsInstance<PlaylistItem>().distinctBy { it.id }
