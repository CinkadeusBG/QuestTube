package com.questtube.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
data class QueueView(
    val title: String?,
    val videos: List<VideoItem>,
    val currentId: String,
    /** How many the list will hold once all of it is loaded, when that is known and more than is loaded (a media server's folder). */
    val total: Int? = null,
)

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
    /** Percent of a video watched here since the app started, by video ID (issue #37). */
    watchedHere: (String) -> Int? = { null },
    /** False for a file from a media server (Phase 10): the folder's videos are the whole list, with nothing related. */
    showRelated: Boolean = true,
    /**
     * Issue #42: the video's details could not load, so no related list is coming. The panel says so and
     * offers [onRetryDetails] (the same as the left card's Try again), where it used to spin for ever.
     */
    detailsFailed: Boolean = false,
    onRetryDetails: () -> Unit = {},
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
        QtCard(dense = true) {
            LazyColumn(
                Modifier.fillMaxSize().stickScrollable("upnext", listState),
                state = listState,
                contentPadding = PaddingValues(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Up next", style = Heading, color = Qt.Text, modifier = Modifier.weight(1f))
                        QtSwitch("Autoplay", autoplay, onChange = onAutoplay)
                    }
                }
                if (queue != null) {
                    item {
                        val at = queue.videos.indexOfFirst { it.id == queue.currentId }
                        val count = if (at >= 0) " · ${at + 1} of ${maxOf(queue.total ?: 0, queue.videos.size)}" else ""
                        Text((queue.title ?: "Playlist") + count, style = Small, color = Qt.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    items(queue.videos, key = { "q:" + it.id }) { v -> VideoRow(v, playing = v.id == queue.currentId, Modifier.animateItem(fadeInSpec = tween(240), placementSpec = tween(240), fadeOutSpec = tween(160)), watchedHere(v.id)) { onQueued(v.id) } }
                    if (showRelated) item { Text("Related", style = Heading, color = Qt.Text, modifier = Modifier.padding(top = 12.dp)) }
                }
                if (showRelated) items(relatedVideos, key = { "r:" + it.id }) { v -> VideoRow(v, playing = false, Modifier.animateItem(fadeInSpec = tween(240), placementSpec = tween(240), fadeOutSpec = tween(160)), watchedHere(v.id)) { onRelated(v.id) } }
                if (showRelated) item {
                    when {
                        related == null && detailsFailed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Couldn't load what's related.", style = Small, color = Qt.Error)
                            QtButton("Try again", onClick = onRetryDetails)
                        }
                        related == null || related.loading -> Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                            QtSpinner(diameter = 48.dp, spinning = active)
                        }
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
private fun VideoRow(v: VideoItem, playing: Boolean, modifier: Modifier = Modifier, watchedHere: Int? = null, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(
        if (hovered) Qt.Hover else if (playing) Qt.Raised else Qt.Hover.copy(alpha = 0f), tween(Qt.QUICK_MS), label = "row",
    )
    Row(
        modifier
            .fillMaxWidth()
            .background(bg, Qt.Corner)
            .border(2.dp, if (playing) Qt.Accent else Color.Transparent, Qt.Corner)
            .clickable(interactionSource = source, indication = null, enabled = !playing, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.width(THUMB_WIDTH).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Qt.Raised)) {
            if (v.thumbnailUrl == null) QtIcon(QtIcons.Film, Modifier.align(Alignment.Center), size = 48.dp, tint = Qt.Faint)
            else AsyncImage(v.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            // The video playing now is left unmarked: its bar would be stale by the minute.
            if (!playing) WatchedMark(com.questtube.state.WatchProgress.shown(v.watchedPercent, watchedHere), small = true)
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
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(v.title, style = Body, color = Qt.Text, maxLines = 3, overflow = TextOverflow.Ellipsis)
            v.channel?.let { Text(it, style = Tiny, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

private val Heading = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Medium)
private val Body = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium)
private val Small = TextStyle(fontSize = 22.sp, lineHeight = 28.sp)
private val Tiny = TextStyle(fontSize = 18.sp)
/** The row's thumbnail: about two fifths of the wider card (issue #12). */
private val THUMB_WIDTH = 200.dp
