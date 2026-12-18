package com.questtube.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale


data class Battery(val percent: Int, val charging: Boolean)

/** Battery level from the sticky battery broadcast, as `dumpsys battery` reports it. No permission needed. */
fun readBattery(context: Context): Battery? {
    val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    return Battery(level * 100 / scale, charging)
}

/**
 * The top panel (`03-architecture.md` 6.3, STA-1): clock on the left, battery on the right, and back,
 * search, home and account between them. The clock follows the device's 12 or 24 hour setting.
 */
@Composable
fun TopBar(canGoBack: Boolean, onBack: () -> Unit, onSearch: () -> Unit, onHome: () -> Unit, onAccount: () -> Unit) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalTime.now()) }
    var battery by remember { mutableStateOf(readBattery(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            battery = readBattery(context)
            // Wake just after the next minute turns over.
            delay(60_000L - (System.currentTimeMillis() % 60_000L) + 200L)
        }
    }
    val clock = if (android.text.format.DateFormat.is24HourFormat(context)) {
        now.format(DateTimeFormatter.ofPattern("HH:mm"))
    } else {
        now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    }
    QtTheme {
        // No card behind the bar (your request, 17 Dec 2026): buttons and shadowed text float over the dark room.
        Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(clock, color = Qt.Text, style = MaterialTheme.typography.bodyLarge.copy(shadow = TextShadow), modifier = Modifier.width(220.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    QtButton("Back", enabled = canGoBack, onClick = onBack)
                    QtButton("Search", onClick = onSearch)
                    QtButton("Home", onClick = onHome)
                    QtButton("Account", onClick = onAccount)
                }
                Row(Modifier.width(220.dp), horizontalArrangement = Arrangement.End) {
                    val b = battery
                    Text(
                        if (b == null) "" else "${b.percent}%" + if (b.charging) " charging" else "",
                        color = if (b != null && b.percent <= 15 && !b.charging) Qt.Error else Qt.Text,
                        style = MaterialTheme.typography.bodyLarge.copy(shadow = TextShadow),
                    )
                }
            }
        }
    }
}
