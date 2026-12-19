package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.questtube.browse.FeedState
import com.questtube.input.stickScrollable
import com.questtube.youtube.feeds.VideoItem

/** The playlist part of Up next: its title and loaded videos, with the one playing marked. */
data class QueueView(val title: String?, val videos: List<VideoItem>, val currentId: String)

/**
 * The right panel while watching (P5-4): the autoplay toggle, the playlist being played (if any) with the
 * current video marked, then related videos, paged as the list nears its end. [related] is null until the
 * video's details arrive.
 */
@Composable
fun UpNextPanel(
    queue: QueueView?,
    related: FeedState?,
    active: Boolean,
    autoplay: Boolean,
    listState: LazyListState,
    onAutoplay: (Boolean) -> Unit,
    onQueued: (String) -> Unit,
    onRelated: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val relatedVideos = related?.items.orEmpty().filterIsInstance<VideoItem>()
    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, relatedVideos.size, active) { if (nearEnd && active) onLoadMore() }
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Panel) {
            LazyColumn(
                Modifier.fillMaxSize().stickScrollable("upnext", listState),
                state = listState,
                contentPadding = PaddingValues(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Up next", style = Heading, color = Qt.Text, modifier = Modifier.weight(1f))
                        QtButton(if (autoplay) "Autoplay on" else "Autoplay off", selected = false) { onAutoplay(!autoplay) }
                    }
                }
                if (queue != null) {
                    item {
                        val at = queue.videos.indexOfFirst { it.id == queue.currentId }
                        val count = if (at >= 0) " · ${at + 1} of ${queue.videos.size}" else ""
                        Text((queue.title ?: "Playlist") + count, style = Small, color = Qt.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    items(queue.videos, key = { "q:" + it.id }) { v -> VideoRow(v, playing = v.id == queue.currentId) { onQueued(v.id) } }
                    item { Text("Related", style = Heading, color = Qt.Text, modifier = Modifier.padding(top = 12.dp)) }
                }
                items(relatedVideos, key = { "r:" + it.id }) { v -> VideoRow(v, playing = false) { onRelated(v.id) } }
                item {
                    when {
                        related == null || related.loading -> Text("Loading…", style = Small, color = Qt.Dim)
                        related.error != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Couldn't load more.", style = Small, color = Qt.Error)
                            QtButton("Try again", onClick = onRetry)
                        }
                        relatedVideos.isEmpty() -> Text("Nothing suggested.", style = Small, color = Qt.Dim)
                        else -> Spacer(Modifier.width(1.dp))
                    }
                }
            }
        }
    }
}

/** One video: thumbnail on the left, title and channel on the right. The playing one has an accent edge. */
@Composable
private fun VideoRow(v: VideoItem, playing: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (hovered) Qt.Hover else Color.Transparent, Qt.Corner)
            .border(3.dp, if (playing) Qt.Accent else Color.Transparent, Qt.Corner)
            .clickable(interactionSource = source, indication = null, enabled = !playing, onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.width(150.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(Qt.Raised)) {
            AsyncImage(v.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            val badge = if (v.isLive) "LIVE" else v.duration
            if (badge != null) Text(
                badge,
                style = Tiny,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .background(if (v.isLive) Qt.Accent else Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            immersiveLabel(v)?.let { label ->
                Text(
                    label,
                    style = Tiny,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(v.title, style = Body, color = Qt.Text, maxLines = 3, overflow = TextOverflow.Ellipsis)
            v.channel?.let { Text(it, style = Tiny, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

private val Heading = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Medium)
private val Body = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium)
private val Small = TextStyle(fontSize = 22.sp, lineHeight = 28.sp)
private val Tiny = TextStyle(fontSize = 18.sp)
