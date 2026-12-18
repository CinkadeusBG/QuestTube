package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * QuestTube's look (P3-5): dark, large type, large targets and an unmistakable hover state, for text
 * read from metres away and pointed at with a controller ray.
 */
object Qt {
    val Background = Color(0xFF16161A)
    val Panel = Color(0xFF1E1E24)
    val Raised = Color(0xFF2A2A33)
    val Hover = Color(0xFF3A3A48)
    val Pressed = Color(0xFF4A4A5C)
    val Text = Color(0xFFF2F2F5)
    val Dim = Color(0xFFB0B0B8)
    val Faint = Color(0xFF6E6E78)
    val Accent = Color(0xFFFF4E45)
    val Error = Color(0xFFFF8A80)

    /** Nothing a pointer must hit is smaller than this, in panel dp. */
    val MinTarget = 72.dp

    val Corner = RoundedCornerShape(16.dp)
}

private val QtTypography = Typography(
    displayLarge = TextStyle(fontSize = 110.sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontSize = 52.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 34.sp),
    bodyMedium = TextStyle(fontSize = 28.sp),
    labelLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun QtTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Qt.Background, surface = Qt.Panel, primary = Qt.Accent,
            onBackground = Qt.Text, onSurface = Qt.Text, error = Qt.Error,
        ),
        typography = QtTypography,
        content = content,
    )
}

/**
 * The one button. Hover lifts the background and draws a bright outline, pressing darkens further, and
 * a disabled button is faint and ignores the pointer.
 */
@Composable
fun QtButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, selected: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val bg = when {
        selected -> Qt.Hover
        !enabled -> Color.Transparent
        pressed -> Qt.Pressed
        hovered -> Qt.Hover
        else -> Qt.Raised
    }
    Box(
        modifier
            .defaultMinSize(minWidth = Qt.MinTarget * 2, minHeight = Qt.MinTarget)
            .background(bg, Qt.Corner)
            .border(3.dp, if (enabled && hovered) Qt.Text else Color.Transparent, Qt.Corner)
            // Selected: the page you are on. A bar in the accent colour marks it; pressing it again does nothing.
            .drawBehind { if (selected) drawRect(Qt.Accent, size = androidx.compose.ui.geometry.Size(8.dp.toPx(), size.height)) }
            .clickable(interactionSource = source, indication = null, enabled = enabled && !selected, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (enabled || selected) Qt.Text else Qt.Faint)
    }
}

/**
 * A button that stays pressable while on (P5-6: like, subscribe, save). On shows the accent bar, like the
 * current page in the navigation; [busy] dims it while its write is in flight.
 */
@Composable
fun QtToggle(label: String, on: Boolean, modifier: Modifier = Modifier, busy: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val bg = when {
        pressed -> Qt.Pressed
        hovered -> Qt.Hover
        on -> Qt.Hover
        else -> Qt.Raised
    }
    Box(
        modifier
            .defaultMinSize(minWidth = Qt.MinTarget * 2, minHeight = Qt.MinTarget)
            .background(bg, Qt.Corner)
            .border(3.dp, if (hovered) Qt.Text else Color.Transparent, Qt.Corner)
            .drawBehind { if (on) drawRect(Qt.Accent, size = androidx.compose.ui.geometry.Size(8.dp.toPx(), size.height)) }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (busy) Qt.Dim else Qt.Text)
    }
}

/** A soft dark shadow, so text drawn with no card behind it stays readable over anything. */
val TextShadow = androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.geometry.Offset(0f, 2f), blurRadius = 8f)
