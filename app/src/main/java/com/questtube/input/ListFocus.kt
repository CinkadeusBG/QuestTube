package com.questtube.input

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

/**
 * D6: which list, if any, is under the pointer. While one is, the stick's forward/back axis scrolls it;
 * otherwise the axis moves the screen, unless a list is named in [always]. Lists mark themselves with [Modifier.stickScrollable]. The SDK's
 * own stick scrolling is switched off (`setPanelControllerScrollFactor(0f)`), so the app alone decides.
 *
 * A sideways list (a channel's playlists row, inside the page's grid) has its own slot: while the pointer
 * is on it, the stick's left/right scrolls it, and forward/back still scrolls the list around it. Its
 * left/right then seeks nothing; the row only exists while browsing.
 */
object ListFocus {
    private val main = Handler(Looper.getMainLooper())

    @Volatile var hovered: Target? = null
        private set
    @Volatile var hoveredSideways: Target? = null
        private set

    class Target(val name: String, val sideways: Boolean = false, val where: () -> String = { "" }, val scroll: (Float) -> Unit)

    fun enter(target: Target) { if (target.sideways) hoveredSideways = target else hovered = target }
    fun exit(target: Target) {
        if (hovered === target) hovered = null
        if (hoveredSideways === target) hoveredSideways = null
    }

    /** Debug: act as if the pointer rested on a list named [name], or on nothing. */
    @Volatile var debugTarget: Target? = null
    @Volatile var debugSideways: Target? = null

    /**
     * A list the stick scrolls wherever the pointer is, by the name it registered: Settings while it is over
     * a video (the owner's word, 20 Dec 2026). There the stick must never move the screen, which would
     * resize the picture behind the page. A list under the pointer still comes first.
     */
    @Volatile var always: String? = null

    private fun target(): Target? = hovered ?: debugTarget ?: always?.let { byName[it] }

    /** Scrolls the list under the pointer, or the [always] one, by [px] (positive shows what is further down). False if none. */
    fun scroll(px: Float): Boolean {
        val t = target() ?: return false
        main.post { t.scroll(px) }
        return true
    }

    /** Scrolls the sideways list under the pointer by [px] (positive shows what is further right). */
    fun scrollSideways(px: Float): Boolean {
        val t = hoveredSideways ?: debugSideways ?: return false
        main.post { t.scroll(px) }
        return true
    }

    fun isOverList() = target() != null
    fun isOverSidewaysList() = (hoveredSideways ?: debugSideways) != null

    /** Registered lists, so the debug command can point at one by name. */
    val byName = java.util.concurrent.ConcurrentHashMap<String, Target>()
}

/**
 * Marks a scrollable list for D6: hovering it hands the stick's forward/back axis to it, or for a
 * [sideways] list (a row), the stick's left/right.
 */
@Composable
fun Modifier.stickScrollable(name: String, state: ScrollableState, sideways: Boolean = false): Modifier {
    val scope = rememberCoroutineScope()
    val target = androidx.compose.runtime.remember(name, state, sideways) {
        ListFocus.Target(name, sideways, where = {
            // Debug: how far the list is scrolled, for the `hover` command.
            (state as? androidx.compose.foundation.lazy.LazyListState)?.let { "item ${it.firstVisibleItemIndex}+${it.firstVisibleItemScrollOffset}px" }
                ?: (state as? androidx.compose.foundation.ScrollState)?.let { "${it.value} of ${it.maxValue} px" } ?: ""
        }) { px -> scope.launch { state.scrollBy(px) } }
    }
    DisposableEffect(target) {
        ListFocus.byName[name] = target
        onDispose {
            ListFocus.exit(target)
            ListFocus.byName.remove(name, target)
            if (ListFocus.debugSideways === target) ListFocus.debugSideways = null
        }
    }
    return this.pointerInput(target) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent()
                when (e.type) {
                    PointerEventType.Enter, PointerEventType.Move -> ListFocus.enter(target)
                    PointerEventType.Exit -> ListFocus.exit(target)
                }
            }
        }
    }
}
