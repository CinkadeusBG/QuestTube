package com.questtube.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.questtube.state.SleepTimer
import kotlinx.coroutines.delay

/**
 * The sleep timer's dialog (issue #29), over the page or over the playing video, which plays on behind it:
 * the time in minutes in a number box, with two buttons that move it five minutes at a time, then Start and
 * Cancel. While a timer is counting down it also says how long is left, Start starts over with the time
 * shown, and Cancel stops the timer altogether. Pressing outside the card, the close button, or Back leaves
 * everything as it was.
 */
@Composable
fun SleepTimerDialog(
    /** The time in the box. */
    minutes: Int,
    onMinutes: (Int) -> Unit,
    timer: SleepTimer,
    onStart: () -> Unit,
    /** The Cancel button: stops a running timer, and closes the dialog. */
    onCancel: () -> Unit,
    /** Closed without a choice: nothing changes. */
    onClose: () -> Unit,
    clock: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    /** Drawn over the playing video, not over a page: the scrim is made as dark to the eye ([Qt.overVideoAlpha]). */
    overVideo: Boolean = false,
) = QtTheme {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(160)) }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.background(Color.Black.copy(alpha = if (overVideo) Qt.overVideoAlpha(0.6f) else 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.testTag(SleepDialogTags.CARD).width(760.dp)
                .graphicsLayer { val s = 0.97f + 0.03f * shown.value; scaleX = s; scaleY = s }
                .clip(Qt.Card).background(Qt.Panel).border(BorderStroke(1.dp, Qt.Line), Qt.Card)
                // Presses on the card stay on the card.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QtIcon(QtIcons.Timer, size = 40.dp, tint = Qt.Dim)
                Spacer(Modifier.width(16.dp))
                Text("Sleep timer", style = MaterialTheme.typography.titleLarge, color = Qt.Text, modifier = Modifier.weight(1f))
                QtIconButton(QtIcons.Close, Modifier.testTag(SleepDialogTags.CLOSE), onClick = onClose)
            }
            Text("Time in minutes", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
            // The number box and its two spinner buttons. Not a text field: at this distance two large
            // buttons are quicker than a keyboard, and five-minute steps are all that was asked for.
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(Qt.MinTarget * 2 + 16.dp).clip(Qt.Corner).background(Qt.Background)
                        .border(2.dp, Qt.Faint, Qt.Corner),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$minutes", Modifier.testTag(SleepDialogTags.MINUTES), color = Qt.Text, maxLines = 1,
                        style = TextStyle(fontSize = 96.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR))
                }
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    QtIconButton(QtIcons.ChevronUp, Modifier.testTag(SleepDialogTags.MORE), iconSize = 44.dp) { onMinutes(SleepTimer.step(minutes, 1)) }
                    QtIconButton(QtIcons.ChevronDown, Modifier.testTag(SleepDialogTags.LESS), iconSize = 44.dp) { onMinutes(SleepTimer.step(minutes, -1)) }
                }
            }
            if (timer.running) {
                val now by produceState(clock(), timer) { while (true) { value = clock(); delay(250) } }
                Text("Counting down: ${SleepTimer.format(timer.remainingMs(now))} left.", Modifier.testTag(SleepDialogTags.LEFT),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR), color = Qt.Text)
            } else {
                Text("At zero the video pauses, the room flashes and an alarm sounds until you press the timer icon.",
                    style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                QtButton("Start", Modifier.weight(1f).testTag(SleepDialogTags.START), icon = QtIcons.Play, onClick = onStart)
                QtButton(if (timer.running) "Cancel timer" else "Cancel", Modifier.weight(1f).testTag(SleepDialogTags.CANCEL),
                    icon = QtIcons.Close, onClick = onCancel)
            }
        }
    }
}

/** The dialog's parts, for the layout tests. */
object SleepDialogTags {
    const val CARD = "sleep-card"
    const val MINUTES = "sleep-minutes"
    const val MORE = "sleep-more"
    const val LESS = "sleep-less"
    const val LEFT = "sleep-left"
    const val START = "sleep-start"
    const val CANCEL = "sleep-cancel"
    const val CLOSE = "sleep-close"
}
