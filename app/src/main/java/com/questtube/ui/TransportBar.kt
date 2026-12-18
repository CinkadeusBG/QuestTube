package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import kotlinx.coroutines.delay

/** What the transport bar shows, read from the player a few times a second. */
data class TransportSnapshot(val positionMs: Long, val durationMs: Long, val bufferedMs: Long, val playing: Boolean)

/**
 * The transport panel (P5-2): a seek bar you point at and drag, then previous, back 10, play/pause,
 * forward 10 and next, with elapsed and total time either side. [read] is polled on the main thread.
 * [onNext] is null while there is nothing to go to (until P5-4 brings Up next and playlists).
 */
@Composable
fun TransportBar(
    read: () -> TransportSnapshot,
    onSeekTo: (Long) -> Unit,
    onStep: (Int) -> Unit,
    onTogglePause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: (() -> Unit)?,
) {
    var snap by remember { mutableStateOf(read()) }
    // Where the pointer holds the bar, as a fraction; null when not dragging. Shown instead of the position.
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    // Where the pointer hovers, so you can see a time before you commit to it.
    var hoverFraction by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            snap = read()
            delay(POLL_MS)
        }
    }
    fun act(block: () -> Unit) { block(); snap = read() }

    val duration = snap.durationMs
    val shownMs = dragFraction?.let { (it * duration).toLong() } ?: snap.positionMs
    QtTheme {
        // No container fill (your request, 17 Dec 2026): the bar and buttons float over the video.
        Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent) {
            Column(Modifier.padding(horizontal = 32.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SeekBar(
                    fraction = TransportTime.fraction(shownMs, duration),
                    buffered = TransportTime.fraction(snap.bufferedMs, duration),
                    hover = hoverFraction,
                    enabled = duration > 0,
                    onHover = { hoverFraction = it },
                    onDrag = { dragFraction = it },
                    onRelease = { f ->
                        dragFraction = null
                        act { onSeekTo((f * duration).toLong()) }
                    },
                    modifier = Modifier.fillMaxWidth().height(SEEK_BAR_HEIGHT),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val hoverLabel = hoverFraction?.takeIf { dragFraction == null && duration > 0 }
                        ?.let { " → " + TransportTime.label((it * duration).toLong(), duration) } ?: ""
                    Text(
                        TransportTime.label(shownMs, duration) + hoverLabel,
                        Modifier.width(TIME_WIDTH),
                        style = MaterialTheme.typography.titleMedium.copy(shadow = TimeShadow),
                        color = if (dragFraction != null) Qt.Accent else Qt.Text,
                    )
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
                        QtButton("Previous") { act(onPrevious) }
                        QtButton("−10") { act { onStep(-1) } }
                        QtButton(if (snap.playing) "Pause" else "Play", Modifier.width(PLAY_WIDTH)) { act(onTogglePause) }
                        QtButton("+10") { act { onStep(1) } }
                        QtButton("Next", enabled = onNext != null) { onNext?.let { act(it) } }
                    }
                    Text(
                        TransportTime.label(duration, duration),
                        Modifier.width(TIME_WIDTH),
                        style = MaterialTheme.typography.titleMedium.copy(shadow = TimeShadow),
                        color = Qt.Text,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}

/**
 * The seek bar. The whole height takes the pointer, though the track drawn is thin. Pressing jumps the
 * knob under the pointer; dragging follows it; the seek happens once, on release, so a drag across the
 * bar is one request for the player and not dozens.
 */
@Composable
private fun SeekBar(
    fraction: Float,
    buffered: Float,
    hover: Float?,
    enabled: Boolean,
    onHover: (Float?) -> Unit,
    onDrag: (Float) -> Unit,
    onRelease: (Float) -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    // Hover until a press; then drag until release.
                    var event = awaitPointerEvent()
                    while (event.changes.none { it.pressed }) {
                        val c = event.changes.first()
                        onHover(if (event.type == PointerEventType.Exit) null else (c.position.x / size.width).coerceIn(0f, 1f))
                        event = awaitPointerEvent()
                    }
                    var f = (event.changes.first().position.x / size.width).coerceIn(0f, 1f)
                    onHover(null)
                    onDrag(f)
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.first()
                        c.consume()
                        if (!c.pressed) break
                        f = (c.position.x / size.width).coerceIn(0f, 1f)
                        onDrag(f)
                    }
                    onRelease(f)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val track = 12.dp.toPx()
            val y = (size.height - track) / 2
            val r = CornerRadius(track / 2)
            drawRoundRect(Qt.Raised, Offset(0f, y), Size(size.width, track), r)
            drawRoundRect(Qt.Hover, Offset(0f, y), Size(size.width * buffered, track), r)
            drawRoundRect(Qt.Accent, Offset(0f, y), Size(size.width * fraction, track), r)
            hover?.let { drawRect(Qt.Text, Offset(size.width * it - 2.dp.toPx(), y - 6.dp.toPx()), Size(4.dp.toPx(), track + 12.dp.toPx())) }
            if (enabled) drawCircle(Qt.Text, 16.dp.toPx(), Offset(size.width * fraction, size.height / 2))
        }
    }
}

private const val POLL_MS = 250L
/** Keeps the times readable over bright video now that the bar has no background. */
private val TimeShadow = androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color.Black, Offset(0f, 2f), blurRadius = 8f)
private val SEEK_BAR_HEIGHT = 56.dp
private val TIME_WIDTH = 300.dp
private val PLAY_WIDTH = 200.dp
