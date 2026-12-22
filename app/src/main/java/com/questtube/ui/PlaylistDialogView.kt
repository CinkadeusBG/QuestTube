package com.questtube.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
    /** The Hide button (issues #20, #21), on tiles where YouTube offers "Not interested". */
    val onHide: ((VideoItem) -> Unit)? = null,
)

/**
 * "Hide" over the page (issues #20, #21): "Not interested" and "Don't recommend channel" for one video.
 * The channel choice asks to confirm first. Pressing outside the card, Close, or Back closes it.
 */
@Composable
fun HideDialogView(
    dialog: com.questtube.browse.HideDialog,
    onNotInterested: () -> Unit,
    onChannel: () -> Unit,
    onConfirmChannel: () -> Unit,
    onGoBack: () -> Unit,
    onClose: () -> Unit,
) = QtTheme {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(160)) }
    val busy = dialog.pending != null
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(820.dp)
                .graphicsLayer { val s = 0.97f + 0.03f * shown.value; scaleX = s; scaleY = s }
                .clip(Qt.Card).background(Qt.Panel).border(BorderStroke(1.dp, Qt.Line), Qt.Card)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Hide", style = MaterialTheme.typography.titleLarge, color = Qt.Text)
                    Text(dialog.video.title, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(20.dp))
                QtIconButton(QtIcons.Close, onClick = onClose)
            }
            val channel = dialog.video.channel ?: "this channel"
            if (dialog.confirmingChannel) {
                Text("Don't recommend $channel?", style = MaterialTheme.typography.bodyLarge, color = Qt.Text)
                Text("YouTube won't recommend videos from this channel to you again.", style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    QtButton(if (dialog.pending == com.questtube.browse.HideKind.CHANNEL) "Sending…" else "Confirm",
                        icon = QtIcons.Check, enabled = !busy, onClick = onConfirmChannel)
                    QtButton("Go back", icon = QtIcons.Back, enabled = !busy, onClick = onGoBack)
                }
            } else {
                QtButton(if (dialog.pending == com.questtube.browse.HideKind.NOT_INTERESTED) "Sending…" else "Not interested",
                    Modifier.fillMaxWidth(), icon = QtIcons.Hide, enabled = !busy, onClick = onNotInterested)
                QtButton("Don't recommend channel", Modifier.fillMaxWidth(), icon = QtIcons.Channels, enabled = !busy, onClick = onChannel)
            }
            dialog.notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Qt.Error) }
        }
    }
}

/**
 * A round button over a thumbnail. The pointer's target is as large as the smallest the panels allow; the
 * disc drawn inside it is smaller and see-through, so it sits on the picture instead of covering it. Under
 * the pointer it fills in, brightens its edge and grows a little, all eased (issue #12).
 */
@Composable
fun ThumbButton(icon: ImageVector, modifier: Modifier = Modifier, dim: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val disc by animateColorAsState(if (hovered) Qt.Hover else Color.Black.copy(alpha = 0.6f), tween(Qt.QUICK_MS), label = "disc")
    val edge by animateColorAsState(Qt.Text.copy(alpha = if (hovered) 0.95f else 0.2f), tween(Qt.QUICK_MS), label = "edge")
    val scale by animateFloatAsState(if (pressed) 0.94f else if (hovered) 1.08f else 1f, tween(Qt.QUICK_MS), label = "scale")
    val ink by animateColorAsState(if (dim) Qt.Dim else Qt.Text, tween(Qt.QUICK_MS), label = "ink")
    Box(
        modifier.size(Qt.MinTarget).clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(60.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .background(disc, CircleShape).border(1.5.dp, edge, CircleShape),
            contentAlignment = Alignment.Center,
        ) { QtIcon(icon, size = 30.dp, tint = ink) }
    }
}

/**
 * "Save to…" over the page: every playlist of the account, Watch later first, each a row with a tick box
 * that is ticked when the playlist holds the video. Pressing outside the card, Close, or Back closes it.
 * [inPanel]: over the left panel while watching (issue #40). That panel is 562 dp wide, too narrow for the
 * dialog's card, so the card covers the whole panel instead.
 */
@Composable
fun PlaylistDialogView(dialog: PlaylistDialog, onToggle: (String) -> Unit, onClose: () -> Unit, inPanel: Boolean = false) = QtTheme {
    // The dialog fades in and its card settles into place, so it does not snap over the page.
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(160)) }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            (if (inPanel) Modifier.fillMaxSize() else Modifier.width(820.dp).heightIn(max = 820.dp))
                .graphicsLayer { val s = 0.97f + 0.03f * shown.value; scaleX = s; scaleY = s }
                .clip(Qt.Card).background(Qt.Panel).border(BorderStroke(1.dp, Qt.Line), Qt.Card)
                // Presses on the card stay on the card.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(if (inPanel) 24.dp else 32.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Save to…", style = MaterialTheme.typography.titleLarge, color = Qt.Text)
                    Text(dialog.title, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(20.dp))
                QtIconButton(QtIcons.Close, onClick = onClose)
            }
            Spacer(Modifier.height(24.dp))
            val options = dialog.options
            when {
                dialog.failed -> Text("Couldn't load your playlists.", style = MaterialTheme.typography.bodyLarge, color = Qt.Error)
                options == null -> Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) { QtSpinner() }
                options.isEmpty() -> Text("No playlists.", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                else -> {
                    val list = rememberLazyListState()
                    LazyColumn(Modifier.weight(1f, fill = false).stickScrollable("dialog", list), state = list,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(options, key = { it.playlistId }) { o ->
                            QtToggle(o.title, o.contains, Modifier.fillMaxWidth(), busy = o.playlistId in dialog.pending, check = true) { onToggle(o.playlistId) }
                        }
                    }
                }
            }
            dialog.notice?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Qt.Error)
            }
        }
    }
}
