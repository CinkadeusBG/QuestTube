package com.questtube.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView

/**
 * Panels fade in and out instead of switching (issue #12 follow-up: "violently fast and jarring").
 *
 * Two halves. [PanelFadeClock] decides, in the scene, when a panel's entity may be hidden: not until its
 * fade-out has run. [FadePanel] is the other half, inside the panel: it animates the panel's own alpha
 * toward what [PanelFade] says the panel should show. The video surface is a compositor layer with no
 * alpha of ours, so it still switches at once; the screen page fading over it is what softens that.
 */
object PanelFade {
    const val IN_MS = 240
    const val OUT_MS = 200

    /** What the layout wants each panel to be: written by the layout system, read by the panels. */
    private val wanted = mutableStateMapOf<PanelId, Boolean>()

    fun publish(shown: Set<PanelId>) {
        for (id in PanelId.entries) {
            val on = id in shown
            if (wanted[id] != on) wanted[id] = on
        }
    }

    fun isWanted(id: PanelId): Boolean = wanted[id] == true

    /** Slow at the end, so a panel settles into place rather than stopping. */
    val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/**
 * Keeps an entity visible for [outMs] after its panel is no longer wanted, so the panel has time to fade.
 * [instant] panels (the video surface) are hidden at once. Pure, so it is tested without the SDK.
 */
class PanelFadeClock(private val outMs: Long = PanelFade.OUT_MS.toLong(), private val instant: Set<PanelId> = setOf(PanelId.SCREEN_VIDEO)) {
    private val hideAt = mutableMapOf<PanelId, Long>()
    private var previous: Set<PanelId> = emptySet()

    /** The panels whose entities should be visible at [nowMs], given the ones [wanted] now. */
    fun update(wanted: Set<PanelId>, nowMs: Long): Set<PanelId> {
        for (id in previous) if (id !in wanted && id !in instant) hideAt[id] = nowMs + outMs
        for (id in wanted) hideAt.remove(id)
        hideAt.entries.removeAll { it.value <= nowMs }
        previous = wanted
        return wanted + hideAt.keys
    }

    /** True while some panel is still fading out, so the caller keeps asking. */
    fun fading(): Boolean = hideAt.isNotEmpty()
}

/** A panel's whole content, faded with the panel's visibility. [background] fades with it. */
@Composable
fun FadePanel(id: PanelId, background: Color = Color.Transparent, content: @Composable () -> Unit) {
    val on = PanelFade.isWanted(id)
    val alpha by animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = tween(if (on) PanelFade.IN_MS else PanelFade.OUT_MS, easing = PanelFade.Ease),
        label = "panel-fade",
    )
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }.background(background)) { content() }
}

/** Sets a panel's content so that it fades with the panel. Use in place of `setContent`. */
fun ComposeView.setFadingContent(id: PanelId, background: Color = Color.Transparent, content: @Composable () -> Unit) {
    setContent { FadePanel(id, background, content) }
}

/**
 * Fades its content in each time [key] changes: the old content goes at once and the new rises from the
 * panel's background, so a page change is not a cut. Nothing stays composed twice.
 */
@Composable
fun FadeInOnChange(key: Any, content: @Composable () -> Unit) {
    val alpha = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { alpha.animateTo(1f, tween(PanelFade.IN_MS, easing = PanelFade.Ease)) }
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }) { content() }
}
