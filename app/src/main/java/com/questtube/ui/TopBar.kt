package com.questtube.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.questtube.screen.PanelFade
import com.questtube.screen.PanelId
import com.questtube.state.SleepTimer
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** [charging]: on a charger, whether or not the battery is taking charge (a full or charge-limited battery is not). */
data class Battery(val percent: Int, val charging: Boolean)

/** Battery level from the sticky battery broadcast, as `dumpsys battery` reports it. No permission needed. */
fun readBattery(context: Context): Battery? =
    context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let(::batteryFrom)

private fun batteryFrom(i: Intent): Battery? {
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    val charging = plugged || status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    return Battery(level * 100 / scale, charging)
}

/**
 * The top panel (`03-architecture.md` 6.3, STA-1): clock on the left, battery on the right, and back,
 * search, home, the sleep timer, the environment, settings and account between them. The clock follows the
 * device's 12 or 24 hour setting. The battery follows the system's battery broadcast, so putting the headset
 * on its charger shows at once. A running sleep timer counts down under the clock (issue #29).
 */
@Composable
fun TopBar(
    canGoBack: Boolean, onBack: () -> Unit, onSearch: () -> Unit, onHome: () -> Unit, onAccount: () -> Unit,
    /** The cog, just before Account (19 Dec 2026): Settings, now a page of its own. */
    onSettings: () -> Unit = {},
    /** The pointer is on the icon row: a trigger press there is a click, so it must not hide the bars (issue #26). */
    onPointerOver: (Boolean) -> Unit = {},
    /** The environment icon, just before the cog (Phase 9, your word 19 Dec 2026): each press moves to the next one. */
    onEnvironment: () -> Unit = {},
    /**
     * The sleep timer (issue #29): its icon sits just before the environment's. Off or counting down, a press
     * opens its dialog; going off, the icon flashes and a press stops the alarm and starts the timer again.
     */
    sleep: SleepTimer = SleepTimer(),
    onSleep: () -> Unit = {},
    /** The timer's clock, milliseconds: `SystemClock.elapsedRealtime` on the headset. */
    clock: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    /**
     * Issue #47: pages are open over a playing video. Its icon, just after Back, closes them all at once and
     * shows the video again. Null: no icon.
     */
    onToVideo: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalTime.now()) }
    var battery by remember { mutableStateOf(readBattery(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            // Wake just after the next minute turns over.
            delay(60_000L - (System.currentTimeMillis() % 60_000L) + 200L)
        }
    }
    DisposableEffect(context) {
        val app = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { batteryFrom(i)?.let { battery = it } }
        }
        ContextCompat.registerReceiver(app, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { app.unregisterReceiver(receiver) }
    }
    val timeOfDay = if (android.text.format.DateFormat.is24HourFormat(context)) {
        now.format(DateTimeFormatter.ofPattern("HH:mm"))
    } else {
        now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    }
    QtTheme {
        val status = statusStyle()
        // No card behind the bar (your request, 17 Dec 2026): buttons and shadowed text float over the dark room.
        Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
            Row(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                // The clock and the battery share what the buttons leave, so the buttons stay centred.
                Column(Modifier.weight(1f)) {
                    Text(timeOfDay, color = Qt.Text, style = status, maxLines = 1)
                    SleepCountdown(sleep, clock)
                }
                // Issue #23: a row of icons in one rounded capsule, in place of icon-and-word buttons.
                Row(
                    Modifier.pointerOver(onPointerOver)
                        .clip(CircleShape).background(Qt.Panel.copy(alpha = 0.82f)).border(1.dp, Qt.Line, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NavIcon(QtIcons.Back, TopBarTags.BACK, enabled = canGoBack, onClick = onBack)
                    onToVideo?.let { NavIcon(QtIcons.ToVideo, TopBarTags.TO_VIDEO, onClick = it) }
                    Divider()
                    NavIcon(QtIcons.Search, TopBarTags.SEARCH, onClick = onSearch)
                    NavIcon(QtIcons.Home, TopBarTags.HOME, onClick = onHome)
                    NavIcon(QtIcons.Timer, TopBarTags.SLEEP, on = sleep.running, flashing = sleep.ringing, onClick = onSleep)
                    NavIcon(QtIcons.Environment, TopBarTags.ENVIRONMENT, onClick = onEnvironment)
                    NavIcon(QtIcons.Cog, TopBarTags.SETTINGS, onClick = onSettings)
                    NavIcon(QtIcons.Account, TopBarTags.ACCOUNT, onClick = onAccount)
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) { battery?.let { BatteryReadout(it) } }
            }
        }
    }
}

/**
 * One icon in the top bar's row (issue #23): a round target with no fill at rest, so the capsule reads as one
 * piece; pointing lifts a disc behind the icon, grows it a little and rings it, eased like every control.
 */
@Composable
private fun NavIcon(
    icon: ImageVector, tag: String, enabled: Boolean = true,
    /** Something this icon stands for is running (the sleep timer): the icon takes the accent colour. */
    on: Boolean = false,
    /** It wants pressing now (the sleep timer going off): the disc behind it pulses in the accent colour. */
    flashing: Boolean = false,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val live = enabled && hovered
    val bg by animateColorAsState(
        when {
            !enabled -> Color.Transparent
            pressed -> Qt.Pressed
            hovered -> Qt.Hover
            else -> Qt.Raised.copy(alpha = 0f)
        },
        tween(Qt.QUICK_MS), label = "nav icon",
    )
    val ring by animateColorAsState(Qt.Text.copy(alpha = if (live) 0.95f else 0f), tween(Qt.QUICK_MS), label = "nav ring")
    val grow by animateFloatAsState(if (live) 1.08f else 1f, tween(Qt.QUICK_MS), label = "nav grow")
    // Only while flashing is there anything running here: at rest the bar redraws nothing.
    val pulse = if (flashing) {
        rememberInfiniteTransition(label = "nav flash")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(SLEEP_FLASH_MS / 2), RepeatMode.Reverse), label = "nav pulse").value
    } else 0f
    Box(
        Modifier.testTag(tag).size(Qt.MinTarget + 12.dp)
            .graphicsLayer { scaleX = grow * (1f + 0.06f * pulse); scaleY = grow * (1f + 0.06f * pulse) }
            .clip(CircleShape).background(if (flashing) lerp(bg, Qt.Accent, pulse) else bg)
            .border(2.dp, if (flashing) Qt.Text.copy(alpha = 0.95f) else ring, CircleShape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { QtIcon(icon, size = 44.dp, tint = when { !enabled -> Qt.Faint; on && !flashing -> Qt.Accent; else -> Qt.Text }) }
}

/** One pulse of the sleep timer's icon, there and back: once a second, two of the room's flashes. */
private const val SLEEP_FLASH_MS = 1000

/**
 * The sleep timer under the clock (issue #29): its icon and the time left, counting down, or "0:00" in the
 * accent colour while it goes off. Nothing when the timer is off. It counts only while the top bar is on
 * show, so a hidden bar redraws nothing.
 */
@Composable
private fun SleepCountdown(sleep: SleepTimer, clock: () -> Long) {
    if (sleep.phase == SleepTimer.Phase.OFF) return
    val shown = PanelFade.isWanted(PanelId.TOP)
    val now by produceState(clock(), sleep, shown) {
        value = clock()
        while (shown && sleep.running) { delay(250); value = clock() }
    }
    val ink = if (sleep.ringing) Qt.Accent else Qt.Text
    Row(Modifier.testTag(TopBarTags.SLEEP_LEFT), verticalAlignment = Alignment.CenterVertically) {
        QtIcon(QtIcons.Timer, size = 24.dp, tint = ink)
        Spacer(Modifier.width(8.dp))
        Text(sleep.label(now).orEmpty(), color = ink, maxLines = 1, style = statusStyle().copy(fontSize = 28.sp))
    }
}

/** The top bar's icons, in their order, for the layout tests. */
object TopBarTags {
    const val BACK = "top-back"
    /** "Back to video", only while pages are over a playing video (issue #47); not in [inOrder]. */
    const val TO_VIDEO = "top-to-video"
    const val SEARCH = "top-search"
    const val HOME = "top-home"
    const val SLEEP = "top-sleep"
    const val ENVIRONMENT = "top-environment"
    const val SETTINGS = "top-settings"
    const val ACCOUNT = "top-account"
    /** The time left on the sleep timer, under the clock. */
    const val SLEEP_LEFT = "top-sleep-left"
    val inOrder = listOf(BACK, SEARCH, HOME, SLEEP, ENVIRONMENT, SETTINGS, ACCOUNT)
}

/** A hairline between Back and the places it does not belong with. */
@Composable
private fun Divider() = Box(Modifier.size(width = 1.5.dp, height = 44.dp).background(Qt.Line.copy(alpha = 0.25f)))

/** Reports whether the pointer is over this element: Enter and Move say yes, Exit says no. */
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

@Composable
private fun statusStyle() = MaterialTheme.typography.bodyLarge.copy(shadow = TextShadow, fontFeatureSettings = TABULAR)

/**
 * The battery (issue #12): a bolt while the headset is on its charger, the battery filled to its level, and
 * the percentage. All of it turns red at 15% or less off the charger.
 */
@Composable
fun BatteryReadout(b: Battery) {
    val ink = if (b.percent <= 15 && !b.charging) Qt.Error else Qt.Text
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (b.charging) {
            QtIcon(QtIcons.Bolt, size = 26.dp, tint = ink)
            Spacer(Modifier.width(4.dp))
        }
        BatteryGlyph(b.percent, ink)
        Spacer(Modifier.width(12.dp))
        Text("${b.percent}%", color = ink, style = statusStyle(), maxLines = 1)
    }
}

/** A battery outline filled to [percent]. */
@Composable
private fun BatteryGlyph(percent: Int, ink: Color) {
    Canvas(Modifier.size(width = 54.dp, height = 28.dp)) {
        val line = 2.5.dp.toPx()
        val nub = 4.dp.toPx()
        val body = Size(size.width - nub - line, size.height - line)
        drawRoundRect(ink, Offset(line / 2, line / 2), body, CornerRadius(7.dp.toPx()), style = Stroke(line))
        drawRoundRect(ink, Offset(size.width - nub, size.height * 0.32f), Size(nub, size.height * 0.36f), CornerRadius(nub / 2))
        val gap = line + 2.5.dp.toPx()
        val full = body.width + line - 2 * gap
        // Never so thin that 1% looks empty.
        val level = (full * percent.coerceIn(0, 100) / 100f).coerceAtLeast(3.dp.toPx())
        drawRoundRect(ink, Offset(gap, gap), Size(level, size.height - 2 * gap), CornerRadius(3.dp.toPx()))
    }
}
