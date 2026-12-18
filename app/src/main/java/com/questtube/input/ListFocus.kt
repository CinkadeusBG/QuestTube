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
 * otherwise the axis moves the screen. Lists mark themselves with [Modifier.stickScrollable]. The SDK's
 * own stick scrolling is switched off (`setPanelControllerScrollFactor(0f)`), so the app alone decides.
 */
object ListFocus {
    private val main = Handler(Looper.getMainLooper())

    @Volatile var hovered: Target? = null
        private set

    class Target(val name: String, val scroll: (Float) -> Unit)

    fun enter(target: Target) { hovered = target }
    fun exit(target: Target) { if (hovered === target) hovered = null }

    /** Debug: act as if the pointer rested on a list named [name], or on nothing. */
    @Volatile var debugTarget: Target? = null

    /** Scrolls the list under the pointer by [px] (positive shows what is further down). False if none. */
    fun scroll(px: Float): Boolean {
        val t = hovered ?: debugTarget ?: return false
        main.post { t.scroll(px) }
        return true
    }

    fun isOverList() = (hovered ?: debugTarget) != null

    /** Registered lists, so the debug command can point at one by name. */
    val byName = java.util.concurrent.ConcurrentHashMap<String, Target>()
}

/** Marks a scrollable list for D6: hovering it hands the stick's forward/back axis to it. */
@Composable
fun Modifier.stickScrollable(name: String, state: ScrollableState): Modifier {
    val scope = rememberCoroutineScope()
    val target = androidx.compose.runtime.remember(name, state) {
        ListFocus.Target(name) { px -> scope.launch { state.scrollBy(px) } }
    }
    DisposableEffect(target) {
        ListFocus.byName[name] = target
        onDispose { ListFocus.exit(target); ListFocus.byName.remove(name, target) }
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
