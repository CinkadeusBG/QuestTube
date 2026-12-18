package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.questtube.browse.FeedState
import com.questtube.input.stickScrollable
import com.questtube.youtube.feeds.VideoItem

/**
 * A page of videos as a grid (BRW-1): thumbnail with duration or LIVE badge, title, channel, views and age.
 * Asks for the next page when the last rows come into view. The grid is named "screen" for the debug
 * `hover` command, so the stick scrolls it (D6).
 */
@Composable
fun VideoGrid(
    title: String,
    feed: FeedState,
    state: LazyGridState,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onSelect: (VideoItem) -> Unit,
) {
    // Near the end: ask for more. The pager ignores the call while a page is in flight or after the last.
    LaunchedEffect(state, feed.items.size) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last -> if (feed.items.isNotEmpty() && last >= feed.items.size - COLUMNS) onLoadMore() }
    }
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Background) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                state = state,
                modifier = Modifier.fillMaxSize().stickScrollable("screen", state),
                contentPadding = PaddingValues(40.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(28.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(36.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(title, style = MaterialTheme.typography.headlineLarge, color = Qt.Text)
                }
                items(feed.items.filterIsInstance<VideoItem>(), key = { it.id }) { v -> VideoTile(v) { onSelect(v) } }
                item(span = { GridItemSpan(maxLineSpan) }) { Footer(feed, onRetry) }
            }
        }
    }
}

@Composable
private fun Footer(feed: FeedState, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        when {
            feed.error != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Couldn't load this page.", style = MaterialTheme.typography.bodyLarge, color = Qt.Error)
                Spacer(Modifier.height(16.dp))
                QtButton("Try again", onClick = onRetry)
            }
            feed.loading -> Text("Loading…", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
            feed.endReached && feed.items.isEmpty() -> Text("Nothing here yet.", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
            else -> Spacer(Modifier.height(1.dp))
        }
    }
}

@Composable
private fun VideoTile(v: VideoItem, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Column(
        Modifier
            .clip(Qt.Corner)
            .background(if (hovered) Qt.Raised else Qt.Background)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(10.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(Qt.Panel)) {
            AsyncImage(model = v.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            val badge = if (v.isLive) "LIVE" else v.duration
            if (badge != null) {
                Text(
                    badge,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Qt.Text,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                        .background(if (v.isLive) Qt.Accent else Qt.Background.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(v.title, style = MaterialTheme.typography.titleMedium, color = Qt.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        v.channel?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        val meta = listOfNotNull(v.views, v.published).joinToString(" · ")
        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, color = Qt.Faint, maxLines = 1)
    }
}

private const val COLUMNS = 4
