package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
data class TransportSnapshot(
    val positionMs: Long,
    val durationMs: Long,
    val bufferedMs: Long,
    val playing: Boolean,
    /** Live (P5-7): position and duration are inside the DVR window, and [behindMs] is the gap to its edge. */
    val live: Boolean = false,
    val behindMs: Long = 0,
)

/** One entry in the quality menu: the height it caps at, and how it reads ("2160p60"). */
data class QualityOption(val height: Int, val label: String)

/**
 * The player settings menu (P5-5): quality from the video's real formats, speed, the curved screen, and
 * the floor's glow and reflection (P6-3), here so the change shows on the floor as you drag. Levels are
 * 0..1; [onFloorDone] saves them when a drag ends.
 * [quality] is the height playing now. An empty [qualities] list means the stream picks (live).
 */
data class PlayerSettings(
    val qualities: List<QualityOption>,
    val quality: Int?,
    val speed: Float,
    val curved: Boolean,
    val onQuality: (Int) -> Unit,
    val onSpeed: (Float) -> Unit,
    val onCurved: (Boolean) -> Unit,
    val floorGlow: Float = 0f,
    val floorReflection: Float = 0f,
    val onFloorGlow: (Float) -> Unit = {},
    val onFloorReflection: (Float) -> Unit = {},
    val onFloorDone: () -> Unit = {},
)

val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/**
 * The transport panel (P5-2): a seek bar you point at and drag, with elapsed and total time below it and a
 * Settings button that opens the player settings above the bar, inside this panel (P5-5: no Compose
 * `Popup` or `Dialog`, which a panel cannot show). The panel is transparent; only the bar, the button and
 * the open menu draw. No transport buttons: you found them redundant with the controller (17 Dec 2026).
 * [read] is polled on the main thread.
 */
@Composable
fun TransportBar(
    read: () -> TransportSnapshot,
    onSeekTo: (Long) -> Unit,
    settings: PlayerSettings,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    onGoLive: () -> Unit = {},
    /** Whether the pointer is on the bar or the open menu, not the empty, see-through part of the panel. */
    onPointerOver: (Boolean) -> Unit = {},
) {
    var snap by remember { mutableStateOf(read()) }
    var overBar by remember { mutableStateOf(false) }
    var overMenu by remember { mutableStateOf(false) }
    LaunchedEffect(overBar, overMenu) { onPointerOver(overBar || overMenu) }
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
        // No container fill (your request, 17 Dec 2026): the bar floats over the video.
        Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                if (menuOpen) SettingsMenu(settings, Modifier.align(Alignment.End).padding(horizontal = 32.dp).pointerOver { overMenu = it })
                Column(
                    Modifier.fillMaxWidth().height(BAR_HEIGHT).pointerOver { overBar = it }.padding(horizontal = 32.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                        // Live: times count back from the edge of the DVR window.
                        fun timeAt(ms: Long) = if (snap.live) TransportTime.liveLabel(duration - ms) else TransportTime.label(ms, duration)
                        val hoverLabel = hoverFraction?.takeIf { dragFraction == null && duration > 0 }
                            ?.let { " → " + timeAt((it * duration).toLong()) } ?: ""
                        val shownBehind = if (dragFraction != null) duration - shownMs else snap.behindMs
                        val atEdge = snap.live && TransportTime.atLiveEdge(shownBehind)
                        Text(
                            (if (snap.live) (if (atEdge) "● LIVE" else TransportTime.liveLabel(shownBehind)) else TransportTime.label(shownMs, duration)) + hoverLabel,
                            Modifier.width(TIME_WIDTH),
                            style = MaterialTheme.typography.titleMedium.copy(shadow = TextShadow),
                            color = if (dragFraction != null || atEdge) Qt.Accent else Qt.Text,
                        )
                        Spacer(Modifier.weight(1f))
                        if (snap.live) {
                            if (!TransportTime.atLiveEdge(snap.behindMs)) QtButton("Go live") { act(onGoLive) }
                        } else Text(
                            TransportTime.label(duration, duration),
                            style = MaterialTheme.typography.titleMedium.copy(shadow = TextShadow),
                            color = Qt.Text,
                            textAlign = TextAlign.End,
                        )
                        Spacer(Modifier.width(24.dp))
                        QtButton("Settings", selected = menuOpen) { onMenu(!menuOpen) }
                        if (menuOpen) { Spacer(Modifier.width(12.dp)); QtButton("Close") { onMenu(false) } }
                    }
                }
            }
        }
    }
}

/** Reports the pointer entering and leaving, without taking any events from what is inside. */
private fun Modifier.pointerOver(onOver: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            when (awaitPointerEvent().type) {
                PointerEventType.Enter, PointerEventType.Move -> onOver(true)
                PointerEventType.Exit -> onOver(false)
            }
        }
    }
}

/** Quality, speed and screen side by side, each a column of choices, the current one marked; the floor's levels below. */
@Composable
private fun SettingsMenu(s: PlayerSettings, modifier: Modifier) {
    Column(
        modifier.background(Qt.Panel.copy(alpha = 0.95f), Qt.Corner).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            MenuColumn("Quality") {
                if (s.qualities.isEmpty()) Text("Set by the stream", style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)
                Choices(s.qualities, { it.label }, { it.height == s.quality }) { s.onQuality(it.height) }
            }
            MenuColumn("Speed") {
                Choices(SPEEDS, { if (it == 1f) "Normal" else "${it}x".replace(".0x", "x") }, { it == s.speed }) { s.onSpeed(it) }
            }
            MenuColumn("Screen") {
                QtButton(if (s.curved) "Curved" else "Flat", Modifier.width(CHOICE_WIDTH)) { s.onCurved(!s.curved) }
            }
        }
        MenuColumn("Floor") {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Level("Glow", s.floorGlow, s.onFloorGlow, s.onFloorDone)
                Level("Reflection", s.floorReflection, s.onFloorReflection, s.onFloorDone)
            }
        }
    }
}

/** A 0..1 level: its name and percentage over a slider. */
@Composable
private fun Level(name: String, value: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Column(Modifier.width(LEVEL_WIDTH)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = Qt.Text)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            colors = SliderDefaults.colors(thumbColor = Qt.Text, activeTrackColor = Qt.Accent, inactiveTrackColor = Qt.Raised),
        )
    }
}

@Composable
private fun MenuColumn(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Qt.Dim)
        content()
    }
}

/** Choices two to a row, so long lists stay short enough to fit above the bar. */
@Composable
private fun <T> Choices(options: List<T>, label: (T) -> String, chosen: (T) -> Boolean, onPick: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in options.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (o in row) QtButton(label(o), Modifier.width(CHOICE_WIDTH), selected = chosen(o)) { onPick(o) }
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
private val SEEK_BAR_HEIGHT = 56.dp
private val TIME_WIDTH = 300.dp
/** The bar's own height at the bottom of the panel; the rest of the panel is room for the menu. */
private val BAR_HEIGHT = 180.dp
private val CHOICE_WIDTH = 200.dp
private val LEVEL_WIDTH = 320.dp
