package com.questtube.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.questtube.browse.FeedState
import com.questtube.state.WatchProgress
import com.questtube.input.stickScrollable
import com.questtube.youtube.feeds.ChannelItem
import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.VideoItem

/**
 * A paged list as a grid (BRW-1, BRW-3): videos, playlists and channels, each with its own tile.
 * [header] goes above the items, across the full width (a channel's header). Asks for the next page when
 * the last row comes into view. Named "screen" for the debug `hover` command, so the stick scrolls it (D6).
 */
@Composable
fun FeedGrid(
    title: String?,
    feed: FeedState,
    state: LazyGridState,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onSelect: (FeedItem) -> Unit,
    header: (@Composable () -> Unit)? = null,
    /** Shows a Refresh button beside the title. */
    onRefresh: (() -> Unit)? = null,
    emptyText: String = "Nothing here yet.",
    /** What to do about a page that did not load, under "Couldn't load this page." */
    errorHelp: String = "Check the headset's connection, then try again.",
    /** The Watch later and playlist buttons on video thumbnails (issues #6, #7). */
    tileActions: TileActions? = null,
    /** A failed thumbnail press, shown under the title. */
    notice: String? = null,
    /** Percent of a video watched here since the app started, by video ID (issue #37). */
    watchedHere: (String) -> Int? = { null },
    /** What a tile shows where its thumbnail would be when it has none (a media server's folders and files). */
    placeholder: (FeedItem) -> androidx.compose.ui.graphics.vector.ImageVector? = { null },
) {
    // Near the end: ask for more. The pager ignores the call while a page is in flight or after the last.
    LaunchedEffect(state, feed.items.size) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                if (feed.items.isNotEmpty() && last >= feed.items.size - COLUMNS) onLoadMore()
            }
    }
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = LocalPageBackground.current) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                state = state,
                modifier = Modifier.fillMaxSize().stickScrollable("screen", state),
                contentPadding = PaddingValues(40.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                if (title != null || onRefresh != null) item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title ?: "", style = MaterialTheme.typography.headlineLarge, color = Qt.Text, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (onRefresh != null) QtButton("Refresh", icon = QtIcons.Refresh, enabled = !feed.loading, onClick = onRefresh)
                    }
                }
                if (notice != null) item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(notice, style = MaterialTheme.typography.bodyLarge, color = Qt.Error)
                }
                if (header != null) item(span = { GridItemSpan(maxLineSpan) }) { header() }
                items(feed.items, key = { it.id }) { item ->
                    // A tile that arrives fades in; one removed fades out; the rest slide, not jump.
                    FeedTile(item, tileActions, Modifier.animateItem(fadeInSpec = tween(240), placementSpec = tween(240), fadeOutSpec = tween(160)),
                        watchedHere = watchedHere(item.id), placeholder = placeholder(item)) { onSelect(item) }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Footer(feed, onRetry, emptyText, errorHelp) }
            }
        }
    }
}

@Composable
private fun Footer(feed: FeedState, onRetry: () -> Unit, emptyText: String, errorHelp: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        when {
            feed.error != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // The first page failing means the page is empty; a later one means only "more" is missing.
                Text(if (feed.items.isEmpty()) "Couldn't load this page." else "Couldn't load more.",
                    style = MaterialTheme.typography.bodyLarge, color = Qt.Error)
                Text(errorHelp, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)
                Spacer(Modifier.height(16.dp))
                QtButton("Try again", icon = QtIcons.Refresh, onClick = onRetry)
            }
            feed.loading -> QtSpinner()
            feed.endReached && feed.items.isEmpty() -> Text(emptyText, style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
            else -> Spacer(Modifier.height(1.dp))
        }
    }
}

/** A tile that lightens under the pointer. [content] is told whether the pointer is over it. */
@Composable
fun HoverTile(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable (hovered: Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(if (hovered) Qt.Raised else Qt.Raised.copy(alpha = 0f), tween(Qt.QUICK_MS), label = "tile")
    Column(
        modifier
            .clip(Qt.Corner)
            .background(bg)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(10.dp),
    ) { content(hovered) }
}

@Composable
fun FeedTile(item: FeedItem, actions: TileActions? = null, modifier: Modifier = Modifier, watchedHere: Int? = null,
             placeholder: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    HoverTile(onClick, modifier) { hovered ->
        when (item) {
            is VideoItem -> {
                Thumbnail(item.thumbnailUrl, if (item.isLive) "LIVE" else item.duration, live = item.isLive, immersive = immersiveLabel(item), placeholder = placeholder) {
                    WatchedMark(WatchProgress.shown(item.watchedPercent, watchedHere))
                    // As on the website: the buttons show while the pointer is over the tile, top right. They
                    // ease in and out (issue #12), so a pointer crossing the grid does not make them flash.
                    if (actions != null) AnimatedVisibility(
                        visible = hovered || actions.busy(item.id),
                        modifier = Modifier.align(Alignment.TopEnd),
                        enter = fadeIn(tween(140)) + scaleIn(tween(140), initialScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f)),
                        exit = fadeOut(tween(110)),
                    ) {
                        val saved = actions.saved(item.id) == true
                        // Side by side along the top, so neither sits on the duration in the corner below.
                        Row(Modifier.padding(4.dp)) {
                            ThumbButton(if (saved) QtIcons.Check else QtIcons.Clock, dim = actions.busy(item.id)) { actions.onWatchLater(item) }
                            ThumbButton(QtIcons.PlaylistAdd) { actions.onPlaylists(item) }
                            // Issues #20, #21: only where YouTube offers "Not interested" for the video.
                            val hide = actions.onHide
                            if (hide != null && item.feedback != null) ThumbButton(QtIcons.Hide) { hide(item) }
                        }
                    }
                }
                Lines(item.title, item.channel, TileText.meta(item))
            }
            is PlaylistItem -> {
                Thumbnail(item.thumbnailUrl, item.videoCount ?: "Playlist", live = false, placeholder = placeholder)
                Lines(item.title, item.subtitle, null)
            }
            is ChannelItem -> {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentAlignment = Alignment.CenterStart) {
                    AsyncImage(item.thumbnailUrl, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxHeight(0.9f).aspectRatio(1f).clip(CircleShape).background(Qt.Panel))
                }
                Lines(item.title, item.subtitle, null)
            }
        }
    }
}

@Composable
private fun Thumbnail(url: String?, badge: String?, live: Boolean, immersive: String? = null,
                      placeholder: androidx.compose.ui.graphics.vector.ImageVector? = null,
                      overlay: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {}) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(Qt.Thumbnail).background(Qt.Panel)) {
        // No picture to fetch: the tile says what it is with an icon, large and faint (Phase 10).
        if (url == null && placeholder != null) QtIcon(placeholder, Modifier.align(Alignment.Center).testTag(TileTags.PLACEHOLDER), size = 96.dp, tint = Qt.Faint)
        else AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (immersive != null) {
            // P8-1: immersive videos are badged top left, away from the duration.
            Text(
                immersive,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Qt.Text,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            )
        }
        if (badge != null) {
            Text(
                badge,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Qt.Text,
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                    .background(if (live) Qt.Accent else Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            )
        }
        overlay()
    }
}

/**
 * Issue #37, "something to indicate I've already seen this one": how much of the video has been watched,
 * drawn as YouTube draws it, a red bar along the foot of the thumbnail. From [WatchProgress.WATCHED_PERCENT]
 * on it also says "Watched", bottom left, where a glance across the grid finds it. Nothing for [percent] null.
 * [small] is the Up next list's thumbnail.
 */
@Composable
fun androidx.compose.foundation.layout.BoxScope.WatchedMark(percent: Int?, small: Boolean = false) {
    if (percent == null || percent <= 0) return
    if (WatchProgress.isWatched(percent)) {
        Text(
            "Watched",
            style = if (small) WatchedSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = Qt.Text,
            maxLines = 1,
            modifier = Modifier.align(Alignment.BottomStart).padding(if (small) 4.dp else 10.dp)
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(if (small) 4.dp else 8.dp))
                .padding(horizontal = if (small) 6.dp else 10.dp, vertical = 2.dp),
        )
    }
    Box(
        Modifier.align(Alignment.BottomStart).fillMaxWidth().height(if (small) 4.dp else 6.dp)
            .background(Color.White.copy(alpha = 0.35f))
            .testTag(WatchedTags.BAR)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(percent / 100f, 0f..1f) },
    ) {
        // Never a sliver too thin to see: a three-hour video left after a minute is still one you started.
        Box(Modifier.fillMaxHeight().fillMaxWidth(maxOf(percent, MIN_DRAWN_PERCENT) / 100f).background(Qt.Accent).testTag(WatchedTags.FILL))
    }
}

private val WatchedSmall = androidx.compose.ui.text.TextStyle(fontSize = 18.sp)
private const val MIN_DRAWN_PERCENT = 6

/** Where a test finds the icon a tile shows in place of a thumbnail. */
object TileTags {
    const val PLACEHOLDER = "tile-placeholder"
}

/** Where a test finds a tile's watched bar and its red part. */
object WatchedTags {
    const val BAR = "watched-bar"
    const val FILL = "watched-fill"
}

/** "360°" or "VR180" for an immersive video's tile, as YouTube labels them; null when flat. */
fun immersiveLabel(item: VideoItem): String? = when (item.immersive) {
    com.questtube.youtube.streams.ProjectionShape.SPHERE_360 -> "360°"
    com.questtube.youtube.streams.ProjectionShape.VR180 -> "VR180"
    com.questtube.youtube.streams.ProjectionShape.FLAT -> null
}

@Composable
private fun Lines(title: String, second: String?, third: String?) {
    Spacer(Modifier.height(12.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = Qt.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
    second?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (!third.isNullOrEmpty()) Text(third, style = MaterialTheme.typography.bodyMedium, color = Qt.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private const val COLUMNS = 4
