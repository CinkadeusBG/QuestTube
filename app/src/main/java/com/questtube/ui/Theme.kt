package com.questtube.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * What a page paints behind itself: [Qt.Background], or nothing over a playing video (issue #47), where the
 * screen draws a scrim instead and the video shows through it.
 */
val LocalPageBackground = androidx.compose.runtime.staticCompositionLocalOf { Qt.Background }

/**
 * QuestTube's look (P3-5, issue #12): dark, large type, large targets and an unmistakable hover state, for
 * text read from metres away and pointed at with a controller ray. Greys are neutral, with no colour cast;
 * the one colour is the accent. Changes of state ease over [QUICK_MS] so nothing snaps.
 */
object Qt {
    val Background = Color(0xFF141414)

    /**
     * The alpha of a black scrim that darkens a video behind a panel by [dim] as the eye sees it. The headset
     * blends a panel over the video's layer in linear light: black at alpha a leaves 1 - a of the light, which
     * looks like (1 - a)^(1/2.2). Black at 60% was measured to leave 65% of the picture's level, not 40%
     * (20 Dec 2026). Inside one panel Compose blends as drawn, so a scrim over a page needs no correction.
     */
    fun overVideoAlpha(dim: Float): Float = 1f - Math.pow((1.0 - dim.coerceIn(0f, 1f)), 2.2).toFloat()

    /**
     * How much a browsing page over a playing video (issue #47) darkens it, as the eye sees it. Darker than
     * Settings' half: a grid's titles sit straight on it, not on cards. The owner's eye decides the number.
     */
    const val BROWSE_OVER_VIDEO_DIM = 0.8f
    val Panel = Color(0xFF1C1C1C)
    val Raised = Color(0xFF2A2A2A)
    val Hover = Color(0xFF3B3B3B)
    val Pressed = Color(0xFF4C4C4C)
    val Text = Color(0xFFF1F1F1)
    val Dim = Color(0xFFAAAAAA)
    val Faint = Color(0xFF717171)
    val Accent = Color(0xFFFF4E45)
    val Error = Color(0xFFFF8A80)
    /** A hairline around a card, so its edge is crisp against the dark room. */
    val Line = Color(0x1AFFFFFF)

    /** Nothing a pointer must hit is smaller than this, in panel dp. */
    val MinTarget = 72.dp

    val Corner = RoundedCornerShape(16.dp)
    /** The side panels and dialogs. */
    val Card = RoundedCornerShape(32.dp)
    val Thumbnail = RoundedCornerShape(12.dp)

    /** How long a hover, press or toggle takes to show. Short: it should be felt, not watched. */
    const val QUICK_MS = 120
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
 * A side panel's card: rounded, with a hairline edge. The panel behind it is transparent. With [dense], the
 * controls inside take the side panels' smaller type (the details and Up next panels, whose text is a step
 * smaller than the screen's), so a button's label is never larger than the title above it.
 */
@Composable
fun QtCard(dense: Boolean = false, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = Qt.Panel, shape = Qt.Card, border = BorderStroke(1.dp, Qt.Line)) {
        CompositionLocalProvider(LocalDense provides dense, content = content)
    }
}

/** The controls inside take the smaller type of a dense card, where many sit in a row (the search filters). */
@Composable
fun QtDense(content: @Composable () -> Unit) = CompositionLocalProvider(LocalDense provides true, content = content)

private val LocalDense = compositionLocalOf { false }
private val DenseLabel = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Medium)

/** The label style and icon size of a control, here or in a dense card. */
@Composable
private fun labelStyle(): TextStyle = if (LocalDense.current) DenseLabel else MaterialTheme.typography.labelLarge

@Composable
private fun iconSize(): Dp = if (LocalDense.current) 28.dp else 32.dp

/** The outline a hovered control wears, eased in and out. */
@Composable
private fun hoverRing(shown: Boolean): State<Color> =
    animateColorAsState(Qt.Text.copy(alpha = if (shown) 0.95f else 0f), tween(Qt.QUICK_MS), label = "ring")

/**
 * The one button. Hover lifts the background and draws a bright outline, pressing lightens further, and a
 * disabled button is faint and ignores the pointer. [selected] is the page you are on or the choice in
 * force: a short accent bar marks it and pressing it again does nothing. [quiet] buttons have no fill until
 * pointed at (the navigation list). [alignStart] puts the icon and label at the left.
 */
@Composable
fun QtButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    icon: ImageVector? = null,
    alignStart: Boolean = false,
    quiet: Boolean = false,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(
        when {
            selected -> Qt.Hover
            !enabled -> Qt.Raised.copy(alpha = 0f)
            pressed -> Qt.Pressed
            hovered -> Qt.Hover
            quiet -> Qt.Raised.copy(alpha = 0f)
            else -> Qt.Raised
        },
        tween(Qt.QUICK_MS), label = "button",
    )
    val ring by hoverRing(enabled && hovered && !selected)
    val ink = if (enabled || selected) Qt.Text else Qt.Faint
    Row(
        modifier
            .defaultMinSize(minWidth = Qt.MinTarget * 2, minHeight = Qt.MinTarget)
            .clip(Qt.Corner)
            .background(bg)
            .border(2.dp, ring, Qt.Corner)
            .drawBehind { if (selected) drawMarker() }
            .clickable(interactionSource = source, indication = null, enabled = enabled && !selected, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignStart) Arrangement.Start else Arrangement.Center,
    ) {
        if (icon != null) {
            QtIcon(icon, size = iconSize(), tint = ink)
            Spacer(Modifier.width(if (alignStart) 20.dp else 14.dp))
        }
        Text(label, style = labelStyle(), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The accent bar on a selected button: short, rounded, just inside the left edge. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMarker() {
    val w = 5.dp.toPx()
    val h = size.height * 0.44f
    drawRoundRect(Qt.Accent, Offset(8.dp.toPx(), (size.height - h) / 2), Size(w, h), CornerRadius(w / 2))
}

/**
 * A button that stays pressable while on (P5-6: like, subscribe, save). On shows [iconOn], the solid form of
 * [icon], on a lifted background. [check] adds a tick box at the right instead, for a list of choices (the
 * "Save to…" dialog). [busy] dims it while its write is in flight.
 */
@Composable
fun QtToggle(
    label: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    icon: ImageVector? = null,
    iconOn: ImageVector? = icon,
    check: Boolean = false,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(
        when {
            pressed -> Qt.Pressed
            hovered || (on && !check) -> Qt.Hover
            else -> Qt.Raised
        },
        tween(Qt.QUICK_MS), label = "toggle",
    )
    val ring by hoverRing(hovered)
    val fade by animateFloatAsState(if (busy) 0.5f else 1f, tween(Qt.QUICK_MS), label = "busy")
    Row(
        modifier
            .defaultMinSize(minWidth = Qt.MinTarget * 2, minHeight = Qt.MinTarget)
            .clip(Qt.Corner)
            .background(bg)
            .border(2.dp, ring, Qt.Corner)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .alpha(fade),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (check) Arrangement.Start else Arrangement.Center,
    ) {
        val shown = if (on) iconOn else icon
        if (shown != null) {
            QtIcon(shown, size = iconSize())
            if (label.isNotEmpty()) Spacer(Modifier.width(14.dp))
        }
        if (label.isNotEmpty()) {
            Text(label, style = labelStyle(), color = Qt.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = if (check) Modifier.weight(1f) else Modifier)
        }
        if (check) {
            Spacer(Modifier.width(16.dp))
            val box by animateColorAsState(if (on) Qt.Text else Qt.Text.copy(alpha = 0f), tween(Qt.QUICK_MS), label = "box")
            Box(
                Modifier.size(40.dp).background(box, RoundedCornerShape(10.dp))
                    .border(2.dp, if (on) Qt.Text else Qt.Faint, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { if (on) QtIcon(QtIcons.Check, size = 28.dp, tint = Qt.Background) }
        }
    }
}

/**
 * A round button that is only an icon. [selected] is on: [iconOn] (the solid form of [icon]) on a lifted
 * background, and a second press still fires, so the same button turns it off.
 */
@Composable
fun QtIconButton(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    iconSize: Dp = 36.dp,
    selected: Boolean = false,
    iconOn: ImageVector = icon,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(
        when {
            pressed -> Qt.Pressed
            hovered || selected -> Qt.Hover
            else -> Qt.Raised
        },
        tween(Qt.QUICK_MS), label = "icon button",
    )
    val ring by hoverRing(hovered)
    Box(
        modifier.size(Qt.MinTarget).clip(CircleShape).background(bg).border(2.dp, ring, CircleShape)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { QtIcon(if (selected) iconOn else icon, size = iconSize) }
}

/** An on/off setting: its name and a switch. The whole row takes the pointer. */
@Composable
fun QtSwitch(label: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(if (pressed) Qt.Pressed else if (hovered) Qt.Hover else Qt.Raised, tween(Qt.QUICK_MS), label = "switch row")
    val ring by hoverRing(hovered)
    val at by animateFloatAsState(if (on) 1f else 0f, tween(160), label = "switch")
    Row(
        modifier
            .defaultMinSize(minHeight = Qt.MinTarget)
            .clip(Qt.Corner)
            .background(bg)
            .border(2.dp, ring, Qt.Corner)
            .clickable(interactionSource = source, indication = null) { onChange(!on) }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = labelStyle(), color = Qt.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(20.dp))
        Canvas(Modifier.size(width = 68.dp, height = 38.dp)) {
            val r = size.height / 2
            drawRoundRect(lerp(Qt.Pressed, Qt.Text, at), cornerRadius = CornerRadius(r))
            drawCircle(lerp(Qt.Dim, Qt.Background, at), r - 5.dp.toPx(), Offset(r + at * (size.width - 2 * r), r))
        }
    }
}

/**
 * Something is loading (issue #12): an arc turning on a faint ring. It turns only while [spinning], which
 * callers tie to the panel being on show: a hidden panel that kept animating would redraw every frame for
 * nobody.
 */
@Composable
fun QtSpinner(modifier: Modifier = Modifier, diameter: Dp = 64.dp, spinning: Boolean = true) {
    val angle: State<Float>? = if (spinning) {
        rememberInfiniteTransition(label = "spinner")
            .animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle")
    } else null
    Canvas(modifier.size(diameter)) {
        val w = size.minDimension * 0.1f
        val inset = Offset(w / 2, w / 2)
        val box = Size(size.width - w, size.height - w)
        drawArc(Qt.Raised, 0f, 360f, useCenter = false, topLeft = inset, size = box, style = Stroke(w))
        // Read here, in the draw phase, so a turn redraws the arc without recomposing anything.
        drawArc(Qt.Text, (angle?.value ?: 0f) - 90f, 96f, useCenter = false, topLeft = inset, size = box, style = Stroke(w, cap = StrokeCap.Round))
    }
}

/** A soft dark shadow, so text drawn with no card behind it stays readable over anything. */
val TextShadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(0f, 2f), blurRadius = 8f)

/** Digits of one width, so a running time does not shift as it counts. */
const val TABULAR = "tnum"
