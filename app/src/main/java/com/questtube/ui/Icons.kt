package com.questtube.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * QuestTube's own icons (issue #12), so every glyph shares one hand: a 24-unit grid, 2-unit strokes with
 * round ends and joins. Outlines for what you can do, solid shapes for what is on (liked, subscribed) and
 * for play and pause. Drawn here as path data, so the app needs no icon library.
 */
object QtIcons {
    val Home = icon(line("M3 10.5 L12 3 L21 10.5 V20 a1 1 0 0 1 -1 1 H15 V14 H9 V21 H4 a1 1 0 0 1 -1 -1 Z"))
    val Subscriptions = icon(
        line("M7 3.5 H17"),
        line("M5 7 H19"),
        line("M5 10.5 H19 a2 2 0 0 1 2 2 V19 a2 2 0 0 1 -2 2 H5 a2 2 0 0 1 -2 -2 V12.5 a2 2 0 0 1 2 -2 Z"),
        solid("M10.5 13.6 L14.5 15.75 L10.5 17.9 Z"),
    )
    val Clock = icon(line(CIRCLE), line(HANDS))
    val History = icon(line("M3 12 A9 9 0 1 0 5.64 5.64 L3 8.3"), line("M3 3.5 V8.3 H7.8"), line(HANDS))
    val ThumbUp = icon(line(THUMB), line("M7 10.5 V20"))
    val ThumbUpOn = icon(solid(THUMB))
    val ThumbDown = icon(line(THUMB), line("M7 10.5 V20"), flipped = true)
    val ThumbDownOn = icon(solid(THUMB), flipped = true)
    val Playlists = icon(line("M3 6 H15"), line("M3 12 H15"), line("M3 18 H10"), solid("M15.5 14.5 L20.5 17.5 L15.5 20.5 Z"))
    val PlaylistAdd = icon(line("M3 6 H15"), line("M3 12 H15"), line("M3 18 H10"), line("M18 13.5 V21.5"), line("M14 17.5 H22"))
    val Back = icon(line("M20 12 H4"), line("M10 6 L4 12 L10 18"))
    val Search = icon(line("M10.5 3.5 a7 7 0 1 0 0 14 a7 7 0 1 0 0 -14 Z"), line("M15.6 15.6 L21 21"))
    val Account = icon(line("M12 3.5 a4 4 0 1 0 0 8 a4 4 0 1 0 0 -8 Z"), line("M4 20.5 a8 8 0 0 1 16 0"))
    /** Two people: the channels you follow. */
    val Channels = icon(
        line("M9 4.5 a3.5 3.5 0 1 0 0 7 a3.5 3.5 0 1 0 0 -7 Z"), line("M2.5 20.5 a6.5 6.5 0 0 1 13 0"),
        line("M15.5 4.9 a3.5 3.5 0 0 1 0 6.7"), line("M18 14.2 a6.5 6.5 0 0 1 3.5 6.3"),
    )
    /** Two sliders: the player's settings. */
    val Tune = icon(
        line("M3 7 H7.5"), line("M10 4.5 a2.5 2.5 0 1 0 0 5 a2.5 2.5 0 1 0 0 -5 Z"), line("M12.5 7 H21"),
        line("M3 17 H11.5"), line("M14 14.5 a2.5 2.5 0 1 0 0 5 a2.5 2.5 0 1 0 0 -5 Z"), line("M16.5 17 H21"),
    )
    val Refresh = icon(line("M20 12 A8 8 0 1 1 17.66 6.34 L20 8.7"), line("M20 3.7 V8.7 H15"))
    val Play = icon(solid("M8 5.5 L18.5 12 L8 18.5 Z"))
    /** The top bar's "Back to video" (issue #47): a screen with the play mark on it. */
    val ToVideo = icon(
        line("M4.5 5 H19.5 a1.5 1.5 0 0 1 1.5 1.5 V17.5 a1.5 1.5 0 0 1 -1.5 1.5 H4.5 a1.5 1.5 0 0 1 -1.5 -1.5 V6.5 a1.5 1.5 0 0 1 1.5 -1.5 Z"),
        solid("M10 8.8 L15.5 12 L10 15.2 Z"),
    )
    /** Hills under a moon: the environment, in the top bar and Settings (Phase 9). */
    val Environment = icon(line("M2.5 19.5 L9 9.5 L13 15.5 L15.5 12 L21.5 19.5 Z"), line("M17.5 3.5 a2.25 2.25 0 1 0 0 4.5 a2.25 2.25 0 1 0 0 -4.5 Z"))
    /** A stopwatch: the sleep timer, in the top bar, its dialog and under the clock (issue #29). */
    val Timer = icon(line("M12 6 a7.5 7.5 0 1 0 0 15 a7.5 7.5 0 1 0 0 -15 Z"), line("M9.5 2.5 H14.5"), line("M12 2.5 V6"),
        line("M12 9.5 V13.5 L14.8 15.6"))
    /** A cog: Settings, in the top bar (19 Dec 2026). Eight teeth round a hub. */
    val Cog = icon(line(gearPath()), line("M12 9 a3 3 0 1 0 0 6 a3 3 0 1 0 0 -6 Z"))
    /** A tall rounded screen with a play mark: Shorts (issue #25). */
    val Shorts = icon(line("M8.5 2.5 H15.5 a2.5 2.5 0 0 1 2.5 2.5 V19 a2.5 2.5 0 0 1 -2.5 2.5 H8.5 a2.5 2.5 0 0 1 -2.5 -2.5 V5 a2.5 2.5 0 0 1 2.5 -2.5 Z"),
        solid("M10.5 9 L15 12 L10.5 15 Z"))
    val Pause = icon(solid("M7 5.5 H9.5 V18.5 H7 Z"), solid("M14.5 5.5 H17 V18.5 H14.5 Z"))
    val Check = icon(line("M5 12.5 L10 17.5 L19 7"))
    val Close = icon(line("M6 6 L18 18"), line("M18 6 L6 18"))
    /** A bookmark: save the video being watched to a playlist (issue #40). */
    val Bookmark = icon(line("M7 3.5 H17 a1.5 1.5 0 0 1 1.5 1.5 V20.5 L12 16.2 L5.5 20.5 V5 a1.5 1.5 0 0 1 1.5 -1.5 Z"))
    /** A circle struck through: "Not interested", "Don't recommend channel" (issues #20, #21). */
    val Hide = icon(line(CIRCLE), line("M5.6 5.6 L18.4 18.4"))
    /** A plane seen in perspective: the floor (issue #19). */
    val Floor = icon(line("M7 8 H21 L17 17 H3 Z"))
    /** A question mark in a circle: help. */
    val Help = icon(line(CIRCLE), line("M9.5 9.5 a2.5 2.5 0 1 1 3.5 2.3 c-0.6 0.3 -1 0.8 -1 1.5 V14"), solid("M12 17 a0.6 0.6 0 1 0 0.01 0 Z"))
    /** Up and down arrows: raise or lower (the floor, issue #19). */
    val Up = icon(line("M12 19 V5"), line("M6 11 L12 5 L18 11"))
    val Down = icon(line("M12 5 V19"), line("M6 13 L12 19 L18 13"))
    val ChevronDown = icon(line("M6 9 L12 15 L18 9"))
    val ChevronUp = icon(line("M6 15 L12 9 L18 15"))
    val Bell = icon(line(BELL), line("M10 21 a2.2 2.2 0 0 0 4 0"))
    val BellOn = icon(solid(BELL), line("M10 21 a2.2 2.2 0 0 0 4 0"))
    val Bolt = icon(solid("M13 2.5 L5.5 13.5 H11.5 L10.5 21.5 L18.5 10 H12.5 Z"))
    /** Three machines on one wire: the media servers on the local network (Phase 10). */
    val Network = icon(
        line("M9 3 H15 V8 H9 Z"), line("M12 8 V12"), line("M5 12 H19"), line("M5 12 V16"), line("M19 12 V16"),
        line("M2.5 16 H7.5 V21 H2.5 Z"), line("M16.5 16 H21.5 V21 H16.5 Z"),
    )
    /** Two drive bays: one media server. */
    val Server = icon(
        line("M5 4 H19 a1.5 1.5 0 0 1 1.5 1.5 V9 a1.5 1.5 0 0 1 -1.5 1.5 H5 a1.5 1.5 0 0 1 -1.5 -1.5 V5.5 a1.5 1.5 0 0 1 1.5 -1.5 Z"),
        line("M5 13.5 H19 a1.5 1.5 0 0 1 1.5 1.5 V18.5 a1.5 1.5 0 0 1 -1.5 1.5 H5 a1.5 1.5 0 0 1 -1.5 -1.5 V15 a1.5 1.5 0 0 1 1.5 -1.5 Z"),
        line("M7.5 7.25 H7.6"), line("M7.5 16.75 H7.6"),
    )
    /** A folder on a media server. */
    val Folder = icon(line("M3 6.5 a1.5 1.5 0 0 1 1.5 -1.5 H9.5 L11.5 7.5 H19.5 a1.5 1.5 0 0 1 1.5 1.5 V18 a1.5 1.5 0 0 1 -1.5 1.5 H4.5 a1.5 1.5 0 0 1 -1.5 -1.5 Z"))
    /** A frame with a play mark: a video file that comes with no picture of its own. */
    val Film = icon(
        line("M4.5 5 H19.5 a1.5 1.5 0 0 1 1.5 1.5 V17.5 a1.5 1.5 0 0 1 -1.5 1.5 H4.5 a1.5 1.5 0 0 1 -1.5 -1.5 V6.5 a1.5 1.5 0 0 1 1.5 -1.5 Z"),
        solid("M10 9 L15 12 L10 15 Z"),
    )
    /**
     * Headphones with a line joining the cups: the same sound in both ears (issue #52). Outline when
     * off, solid cups when on, as [ThumbUp] and [ThumbUpOn].
     */
    val Mono = icon(
        line("M4 14 V12 a8 8 0 0 1 16 0 V14"),
        line("M2.5 13.5 h5 a1 1 0 0 1 1 1 V20 a1 1 0 0 1 -1 1 h-5 a1 1 0 0 1 -1 -1 V14.5 a1 1 0 0 1 1 -1 Z"),
        line("M16.5 13.5 h5 a1 1 0 0 1 1 1 V20 a1 1 0 0 1 -1 1 h-5 a1 1 0 0 1 -1 -1 V14.5 a1 1 0 0 1 1 -1 Z"),
        line("M8.5 17.5 H15.5"),
    )
    val MonoOn = icon(
        line("M4 14 V12 a8 8 0 0 1 16 0 V14"),
        solid("M2.5 13.5 h5 a1 1 0 0 1 1 1 V20 a1 1 0 0 1 -1 1 h-5 a1 1 0 0 1 -1 -1 V14.5 a1 1 0 0 1 1 -1 Z"),
        solid("M16.5 13.5 h5 a1 1 0 0 1 1 1 V20 a1 1 0 0 1 -1 1 h-5 a1 1 0 0 1 -1 -1 V14.5 a1 1 0 0 1 1 -1 Z"),
        line("M8.5 17.5 H15.5"),
    )
}

/** An icon in the panel's ink. Icons carry no meaning by themselves here: each sits beside a label or a state. */
@Composable
fun QtIcon(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 32.dp, tint: Color = Qt.Text) {
    Icon(icon, contentDescription = null, modifier = modifier.size(size), tint = tint)
}

private const val CIRCLE = "M12 3 a9 9 0 1 0 0 18 a9 9 0 1 0 0 -18 Z"
private const val HANDS = "M12 7.5 V12 L15.2 14"
private const val THUMB = "M7 10.5 L11 3 a2.5 2.5 0 0 1 2.5 2.5 V9 H18.5 a2 2 0 0 1 1.97 2.35 l-1.2 7 a2 2 0 0 1 -1.97 1.65 " +
    "H4.5 a1.5 1.5 0 0 1 -1.5 -1.5 V12 a1.5 1.5 0 0 1 1.5 -1.5 Z"
private const val BELL = "M6 16.5 V11 a6 6 0 0 1 12 0 V16.5 l1.5 2 H4.5 Z"

/** A cog's outline: eight square-ish teeth between radius 7 (root) and 9.5 (tip), centred in the 24 grid. */
private fun gearPath(teeth: Int = 8, root: Double = 7.0, tip: Double = 9.5): String {
    val step = 2 * Math.PI / teeth
    fun pt(r: Double, a: Double) = "%.2f %.2f".format(java.util.Locale.US, 12 + r * Math.cos(a), 12 + r * Math.sin(a))
    val pts = (0 until teeth).flatMap { i ->
        val a = i * step
        listOf(pt(root, a - step * 0.30), pt(tip, a - step * 0.17), pt(tip, a + step * 0.17), pt(root, a + step * 0.30))
    }
    return "M" + pts.joinToString(" L") + " Z"
}

private class Part(val data: String, val solid: Boolean)

private fun line(data: String) = Part(data, solid = false)
private fun solid(data: String) = Part(data, solid = true)

/** [flipped] turns the icon upside down: thumbs down is thumbs up, turned. */
private fun icon(vararg parts: Part, flipped: Boolean = false): ImageVector {
    val ink = SolidColor(Color.Black) // replaced by the tint when drawn
    val b = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    if (flipped) b.addGroup(scaleY = -1f, pivotY = 12f)
    for (p in parts) {
        b.addPath(
            pathData = addPathNodes(p.data),
            fill = if (p.solid) ink else null,
            stroke = ink,
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    if (flipped) b.clearGroup()
    return b.build()
}
