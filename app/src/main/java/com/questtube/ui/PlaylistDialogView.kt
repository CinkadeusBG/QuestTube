package com.questtube.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.questtube.browse.PlaylistDialog
import com.questtube.input.stickScrollable
import com.questtube.youtube.feeds.VideoItem

/** The thumbnail buttons of a video tile (issues #6, #7). */
class TileActions(
    /** Whether the video is in Watch later; null when the app does not know. */
    val saved: (String) -> Boolean?,
    val busy: (String) -> Boolean,
    val onWatchLater: (VideoItem) -> Unit,
    val onPlaylists: (VideoItem) -> Unit,
)

/** The icons a thumbnail button draws, in white on its dark disc. */
enum class TileIcon { CLOCK, CHECK, PLAYLIST_ADD }

/** A round button over a thumbnail, as large as the smallest target the panels allow. */
@Composable
fun ThumbButton(icon: TileIcon, modifier: Modifier = Modifier, dim: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier
            .size(Qt.MinTarget)
            .background(if (hovered) Qt.Hover else Qt.Background.copy(alpha = 0.85f), CircleShape)
            .border(3.dp, if (hovered) Qt.Text else Color.Transparent, CircleShape)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(36.dp)) { drawIcon(icon, if (dim) Qt.Dim else Qt.Text) }
    }
}

private fun DrawScope.drawIcon(icon: TileIcon, color: Color) {
    val w = size.width
    val stroke = w * 0.1f
    when (icon) {
        TileIcon.CLOCK -> {
            drawCircle(color, radius = w * 0.44f, style = Stroke(stroke))
            drawLine(color, center, Offset(center.x, w * 0.22f), stroke, StrokeCap.Round)
            drawLine(color, center, Offset(w * 0.7f, w * 0.62f), stroke, StrokeCap.Round)
        }
        TileIcon.CHECK -> {
            drawLine(color, Offset(w * 0.12f, w * 0.52f), Offset(w * 0.4f, w * 0.8f), stroke * 1.2f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.4f, w * 0.8f), Offset(w * 0.9f, w * 0.2f), stroke * 1.2f, StrokeCap.Round)
        }
        TileIcon.PLAYLIST_ADD -> {
            for ((i, y) in listOf(0.2f, 0.45f, 0.7f).withIndex()) {
                drawLine(color, Offset(w * 0.06f, w * y), Offset(w * if (i < 2) 0.62f else 0.4f, w * y), stroke, StrokeCap.Round)
            }
            drawLine(color, Offset(w * 0.56f, w * 0.75f), Offset(w * 0.94f, w * 0.75f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.75f, w * 0.56f), Offset(w * 0.75f, w * 0.94f), stroke, StrokeCap.Round)
        }
    }
}

/**
 * "Save to…" over the page: every playlist of the account, Watch later first, each a toggle that is on when
 * the playlist holds the video. Pressing outside the card, Close, or Back closes it.
 */
@Composable
fun PlaylistDialogView(dialog: PlaylistDialog, onToggle: (String) -> Unit, onClose: () -> Unit) = QtTheme {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(820.dp).heightIn(max = 820.dp).background(Qt.Panel, Qt.Corner)
                // Presses on the card stay on the card.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(32.dp),
        ) {
            Text("Save to…", style = MaterialTheme.typography.titleLarge, color = Qt.Text)
            Text(dialog.title, style = MaterialTheme.typography.bodyLarge, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(20.dp))
            val options = dialog.options
            when {
                dialog.failed -> Text("Couldn't load your playlists.", style = MaterialTheme.typography.bodyLarge, color = Qt.Error)
                options == null -> Text("Loading…", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                options.isEmpty() -> Text("No playlists.", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                else -> {
                    val list = rememberLazyListState()
                    LazyColumn(Modifier.weight(1f, fill = false).stickScrollable("dialog", list), state = list,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(options, key = { it.playlistId }) { o ->
                            QtToggle(o.title, o.contains, Modifier.fillMaxWidth(), busy = o.playlistId in dialog.pending) { onToggle(o.playlistId) }
                        }
                    }
                }
            }
            dialog.notice?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Qt.Error)
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { QtButton("Close", onClick = onClose) }
        }
    }
}
