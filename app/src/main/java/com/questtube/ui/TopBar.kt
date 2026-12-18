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

private val BarGrey = Color(0xFF1E1E24)
private val Dim = Color(0xFFB0B0B8)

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
    MaterialTheme(colorScheme = darkColorScheme(background = BarGrey)) {
        Surface(Modifier.fillMaxSize(), color = BarGrey) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(clock, color = Color.White, fontSize = 36.sp, modifier = Modifier.width(200.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    BarButton("Back", enabled = canGoBack, onClick = onBack)
                    BarButton("Search", onClick = onSearch)
                    BarButton("Home", onClick = onHome)
                    BarButton("Account", onClick = onAccount)
                }
                Row(Modifier.width(200.dp), horizontalArrangement = Arrangement.End) {
                    val b = battery
                    Text(
                        if (b == null) "" else "${b.percent}%" + if (b.charging) " charging" else "",
                        color = if (b != null && b.percent <= 15 && !b.charging) Color(0xFFFF8A80) else Color.White,
                        fontSize = 32.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun BarButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(label, fontSize = 32.sp, color = if (enabled) Color.White else Dim.copy(alpha = 0.4f))
    }
    Spacer(Modifier.width(4.dp))
}
