package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    /** The floor's height and tilt (issue #19), the same setting as on the Settings page. */
    val floor: com.questtube.scene.FloorAdjust = com.questtube.scene.FloorAdjust(),
    val onFloor: (com.questtube.scene.FloorAdjust) -> Unit = {},
)

val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/**
 * The transport panel (P5-2): a seek bar you point at and drag, with elapsed and total time below it and a
 * Settings button that opens the player settings above the bar, inside this panel (P5-5: no Compose
 * `Popup` or `Dialog`, which a panel cannot show). The panel is transparent; only the bar, the buttons and
 * the open menu draw. Left of the time is the play/pause button (issue #12), there whenever the bar is: it
 * shows what a press does, pause while playing and play while paused, and pressing it does that through
 * [onPlayPause], as A does. The other transport buttons stay gone: you found them redundant with the
 * controller (17 Dec 2026). [read] is polled on the main thread.
 *
 * Above the seek bar is the video's [title] on one line (the owner, 21 Dec 2026), so the bar alone says what
 * is playing, without the details panel. Its line is kept while the title is not known yet, so nothing
 * moves when it arrives.
 */
@Composable
fun TransportBar(
    read: () -> TransportSnapshot,
    onSeekTo: (Long) -> Unit,
    settings: PlayerSettings,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    onGoLive: () -> Unit = {},
    onPlayPause: () -> Unit = {},
    title: String? = null,
    /** Whether the pointer is on the bar or the open menu, not the empty, see-through part of the panel. */
    onPointerOver: (Boolean) -> Unit = {},
    /** Issue #52: Mono is on for this video. */
    mono: Boolean = false,
    /** Null hides the button: a file whose sound is not stereo, or a caller that does not offer Mono. */
    onMono: ((Boolean) -> Unit)? = null,
) {
    var snap by remember { mutableStateOf(read()) }
    var overBar by remember { mutableStateOf(false) }
    var overMenu by remember { mutableStateOf(false) }
    LaunchedEffect(overBar, overMenu) { onPointerOver(overBar || overMenu) }
    // Where the pointer holds the bar, as a fraction; null when not dragging. Shown instead of the position.
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    // Where the pointer hovers, so you can see a time before you commit to it.
    var hoverFraction by remember { mutableStateOf<Float?>(null) }
    // The two loops below start once and never restart, so they reach [read] through state that every
    // recomposition refreshes. A block that outlives a recomposition keeps whatever it captured (issue #17).
    val currentRead by rememberUpdatedState(read)
    LaunchedEffect(Unit) {
        while (true) {
            snap = currentRead()
            delay(POLL_MS)
        }
    }
    // Playing or paused is read more often than the rest, so the icon follows A without a visible wait. It
    // changes only when the answer does, so the faster poll redraws nothing in between.
    val playing by produceState(snap.playing) {
        while (true) { value = currentRead().playing; delay(PLAYING_POLL_MS) }
    }
    fun act(block: () -> Unit) { block(); snap = read() }

    val duration = snap.durationMs
    val shownMs = dragFraction?.let { (it * duration).toLong() } ?: snap.positionMs
    QtTheme {
        // No container fill (your request, 17 Dec 2026): the bar floats over the video.
        Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                if (menuOpen) SettingsMenu(settings, Modifier.align(Alignment.End).padding(horizontal = 32.dp).testTag(PLAYER_MENU_TAG).pointerOver { overMenu = it })
                Column(
                    Modifier.fillMaxWidth().height(BAR_HEIGHT).pointerOver { overBar = it }.padding(horizontal = 32.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.fillMaxWidth().height(TITLE_HEIGHT), contentAlignment = Alignment.CenterStart) {
                        if (!title.isNullOrBlank()) Text(
                            title,
                            Modifier.testTag(TRANSPORT_TITLE_TAG),
                            style = MaterialTheme.typography.titleMedium.copy(shadow = TextShadow),
                            color = Qt.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    SeekBar(
                        fraction = TransportTime.fraction(shownMs, duration),
                        buffered = TransportTime.fraction(snap.bufferedMs, duration),
                        hover = hoverFraction,
                        enabled = duration > 0,
                        onHover = { hoverFraction = it },
                        onDrag = { dragFraction = it },
                        onRelease = { f ->
                            dragFraction = null
                            // The length is read from the player at the drop, not taken from the last time
                            // this was composed, so the drop always lands in the video playing now (issue #17).
                            act { TransportTime.at(f, read().durationMs)?.let(onSeekTo) }
                        },
                        modifier = Modifier.fillMaxWidth().height(SEEK_BAR_HEIGHT),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        QtIconButton(if (playing) QtIcons.Pause else QtIcons.Play, onClick = { act(onPlayPause) })
                        Spacer(Modifier.width(24.dp))
                        // Live: times count back from the edge of the DVR window.
                        fun timeAt(ms: Long) = if (snap.live) TransportTime.liveLabel(duration - ms) else TransportTime.label(ms, duration)
                        val hoverLabel = hoverFraction?.takeIf { dragFraction == null && duration > 0 }
                            ?.let { " → " + timeAt((it * duration).toLong()) } ?: ""
                        val shownBehind = if (dragFraction != null) duration - shownMs else snap.behindMs
                        val atEdge = snap.live && TransportTime.atLiveEdge(shownBehind)
                        Text(
                            (if (snap.live) (if (atEdge) "● LIVE" else TransportTime.liveLabel(shownBehind)) else TransportTime.label(shownMs, duration)) + hoverLabel,
                            Modifier.width(TIME_WIDTH),
                            style = MaterialTheme.typography.titleMedium.copy(shadow = TextShadow, fontFeatureSettings = TABULAR),
                            maxLines = 1,
                            color = if (dragFraction != null || atEdge) Qt.Accent else Qt.Text,
                        )
                        Spacer(Modifier.weight(1f))
                        if (snap.live) {
                            if (!TransportTime.atLiveEdge(snap.behindMs)) QtButton("Go live") { act(onGoLive) }
                        } else Text(
                            TransportTime.label(duration, duration),
                            style = MaterialTheme.typography.titleMedium.copy(shadow = TextShadow, fontFeatureSettings = TABULAR),
                            color = Qt.Text,
                            textAlign = TextAlign.End,
                        )
                        Spacer(Modifier.width(24.dp))
                        // Before Settings, so the button stays put when the menu opens and Close appears.
                        // Icon only, the owner's word of 31 Dec 2026: the labelled button was too wide.
                        // QtIconButton stays pressable while on, so a second press turns Mono off.
                        if (onMono != null) {
                            QtIconButton(
                                QtIcons.Mono,
                                modifier = Modifier.testTag(MONO_BUTTON_TAG).semantics { selected = mono },
                                selected = mono,
                                iconOn = QtIcons.MonoOn,
                            ) { onMono(!mono) }
                            Spacer(Modifier.width(12.dp))
                        }
                        QtButton("Settings", icon = QtIcons.Tune, selected = menuOpen) { onMenu(!menuOpen) }
                        if (menuOpen) { Spacer(Modifier.width(12.dp)); QtButton("Close", icon = QtIcons.Close) { onMenu(false) } }
                    }
                }
            }
        }
    }
}

/** Reports the pointer entering and leaving, without taking any events from what is inside. */
private fun Modifier.pointerOver(onOver: (Boolean) -> Unit): Modifier = pointerInput(onOver) {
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
        modifier.background(Qt.Panel.copy(alpha = 0.95f), Qt.Card).border(1.dp, Qt.Line, Qt.Card).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            MenuColumn("Quality") {
                if (s.qualities.isEmpty()) Text("Set by the stream", style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)
                // Up to eight in two columns; a video with more (4320p and all below it) takes three, so the
                // menu is never taller than the room above the bar.
                Choices(s.qualities, { it.label }, { it.height == s.quality }, perRow = if (s.qualities.size > 8) 3 else 2) { s.onQuality(it.height) }
            }
            MenuColumn("Speed") {
                Choices(SPEEDS, { if (it == 1f) "Normal" else "${it}x".replace(".0x", "x") }, { it == s.speed }) { s.onSpeed(it) }
            }
            MenuColumn("Screen") {
                Choices(listOf(false, true), { if (it) "Curved" else "Flat" }, { it == s.curved }, perRow = 1) { s.onCurved(it) }
            }
        }
        MenuColumn("Floor") {
            // The levels at full width, and height and tilt (issue #19) on their own line under them. Each press
            // is one step, as on the Settings page, and saves.
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Level("Glow", s.floorGlow, s.onFloorGlow, s.onFloorDone)
                Level("Reflection", s.floorReflection, s.onFloorReflection, s.onFloorDone)
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.Bottom) {
                Step("Height", s.floor.heightLabel, FLOOR_HEIGHT_TAG, { s.onFloor(s.floor.raised(-1)) }, { s.onFloor(s.floor.raised(1)) })
                Step("Tilt", s.floor.tiltLabel, FLOOR_TILT_TAG, { s.onFloor(s.floor.tilted(-1)) }, { s.onFloor(s.floor.tilted(1)) })
                // Level the floor again; greyed out while it is level.
                Box(Modifier.testTag(FLOOR_RESET_TAG).alpha(if (s.floor.isLevel) 0.35f else 1f)) {
                    QtIconButton(QtIcons.Refresh) { if (!s.floor.isLevel) s.onFloor(com.questtube.scene.FloorAdjust()) }
                }
            }
        }
    }
}

/** A 0..1 level: its name and percentage over a slider. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Level(name: String, value: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val colors = SliderDefaults.colors(thumbColor = Qt.Text, activeTrackColor = Qt.Accent, inactiveTrackColor = Qt.Raised)
    Column(Modifier.width(LEVEL_WIDTH)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = Qt.Text)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            colors = colors,
            // Material's track ends in a dot in the active colour. Under the percentage it reads as a stray mark.
            track = { SliderDefaults.Track(it, colors = colors, drawStopIndicator = null) },
        )
    }
}

/**
 * A floor setting moved in steps (issue #19): its name over a down button, the value and an up button. The value
 * sits between the buttons in a fixed width on one line, so "+0.90 m" never wraps and the buttons never move.
 */
@Composable
private fun Step(name: String, value: String, tag: String, onLess: () -> Unit, onMore: () -> Unit) {
    Column(Modifier.testTag(tag), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = Qt.Text)
        Row(verticalAlignment = Alignment.CenterVertically) {
            QtIconButton(QtIcons.Down, onClick = onLess)
            Text(
                value,
                Modifier.width(STEP_VALUE_WIDTH),
                style = MaterialTheme.typography.bodyMedium,
                color = Qt.Dim,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
            QtIconButton(QtIcons.Up, onClick = onMore)
        }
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
private fun <T> Choices(options: List<T>, label: (T) -> String, chosen: (T) -> Boolean, perRow: Int = 2, onPick: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in options.chunked(perRow)) {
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
 *
 * The pointer block starts once, on the first pointer event, and then keeps running: in this Compose
 * version (UI 1.7) a recomposition that brings new callbacks but the same key does not restart it. So it
 * calls [onHover], [onDrag] and [onRelease] through `rememberUpdatedState`. Called directly, it kept the
 * callbacks it started with, and with them the first video's length: every drop on a later video landed
 * at that fraction of the first one (issue #17).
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
    val hovered by rememberUpdatedState(onHover)
    val dragged by rememberUpdatedState(onDrag)
    val released by rememberUpdatedState(onRelease)
    Box(
        modifier
            .testTag(SEEK_BAR_TAG)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    // Hover until a press; then drag until release.
                    var event = awaitPointerEvent()
                    while (event.changes.none { it.pressed }) {
                        val c = event.changes.first()
                        hovered(if (event.type == PointerEventType.Exit) null else (c.position.x / size.width).coerceIn(0f, 1f))
                        event = awaitPointerEvent()
                    }
                    var f = (event.changes.first().position.x / size.width).coerceIn(0f, 1f)
                    hovered(null)
                    dragged(f)
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.first()
                        c.consume()
                        if (!c.pressed) break
                        f = (c.position.x / size.width).coerceIn(0f, 1f)
                        dragged(f)
                    }
                    released(f)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val track = 10.dp.toPx()
            val y = (size.height - track) / 2
            val r = CornerRadius(track / 2)
            // The rest of the track is see-through white on a see-through dark rim: light grey over dark
            // video, dark grey over bright video, so it shows on both with no card behind the bar.
            val rim = 1.5.dp.toPx()
            drawRoundRect(Color.Black.copy(alpha = 0.4f), Offset(-rim, y - rim), Size(size.width + 2 * rim, track + 2 * rim), CornerRadius(track / 2 + rim))
            drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(0f, y), Size(size.width, track), r)
            drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(0f, y), Size(size.width * buffered, track), r)
            drawRoundRect(Qt.Accent, Offset(0f, y), Size(size.width * fraction, track), r)
            hover?.let {
                val tick = 4.dp.toPx()
                drawRoundRect(Qt.Text, Offset(size.width * it - tick / 2, y - 7.dp.toPx()), Size(tick, track + 14.dp.toPx()), CornerRadius(tick / 2))
            }
            if (enabled) {
                val at = Offset(size.width * fraction, size.height / 2)
                // A dark rim keeps the knob's edge visible where the picture behind it is white.
                drawCircle(Color.Black.copy(alpha = 0.35f), 17.dp.toPx(), at)
                drawCircle(Qt.Text, 15.dp.toPx(), at)
            }
        }
    }
}

/** Names the seek bar for the UI test that drops on it (issue #17). */
internal const val SEEK_BAR_TAG = "seek-bar"
internal const val TRANSPORT_TITLE_TAG = "transport-title"
internal const val PLAYER_MENU_TAG = "player-menu"
internal const val MONO_BUTTON_TAG = "mono-button"

private const val POLL_MS = 250L
private const val PLAYING_POLL_MS = 50L
/** Keeps the times readable over bright video now that the bar has no background. */
private val SEEK_BAR_HEIGHT = 56.dp
private val TIME_WIDTH = 300.dp
/** The title's line above the seek bar: one line of the bar's type, with room for its shadow. */
private val TITLE_HEIGHT = 44.dp
/**
 * The bar's own height at the bottom of the panel; the rest of the panel is room for the menu. 180 dp until
 * the title's line was added above the seek bar (44 dp and the 8 dp gap under it).
 */
private val BAR_HEIGHT = 232.dp
private val CHOICE_WIDTH = 190.dp
private val LEVEL_WIDTH = 320.dp
private val STEP_VALUE_WIDTH = 100.dp
const val FLOOR_HEIGHT_TAG = "floor-height"
const val FLOOR_TILT_TAG = "floor-tilt"
const val FLOOR_RESET_TAG = "floor-reset"
