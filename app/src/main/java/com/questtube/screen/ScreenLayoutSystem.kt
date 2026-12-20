package com.questtube.screen

import android.os.SystemClock
import com.meta.spatial.core.SystemBase
import com.questtube.state.AppState
import kotlinx.coroutines.flow.StateFlow

/**
 * Keeps the rig's panels in step with the app state: which panels show. Runs every frame but only
 * touches components when the state or the layout changed. Layout changes (distance, curve) arrive in
 * later Phase 3 tasks through [invalidateLayout].
 */
class ScreenLayoutSystem(
    private val rig: ScreenRig,
    private val state: StateFlow<AppState>,
    /** Debug only: the P2 bench commands play a video outside `Watching`; show the picture anyway. */
    private val directPlayback: () -> Boolean = { false },
    /** False until the video's first frame is drawn; the screen UI stands in, so no old frame shows. */
    private val videoReady: () -> Boolean = { true },
    /** True for a moment after a seek with the menus hidden: the transport bar shows as a seek readout. */
    private val transportPeek: () -> Boolean = { false },
    /** True while a 360 video shows on its sphere (P8-2): the flat picture stays hidden. */
    private val immersive: () -> Boolean = { false },
    /** Issue #26: the setting "Show top nav with progress bar". */
    private val topWithTransport: () -> Boolean = { false },
    /** Issue #29: the sleep timer's dialog is open over the screen. */
    private val dialog: () -> Boolean = { false },
    /** Issue #29: the sleep timer is going off, so the top bar and its icon show. */
    private val alarm: () -> Boolean = { false },
) : SystemBase() {
    private var shown: Set<PanelId>? = null
    private var wanted: Set<PanelId>? = null
    private var layoutDirty = true
    private val fade = PanelFadeClock()

    fun invalidateLayout() { layoutDirty = true }

    override fun execute() {
        if (layoutDirty) {
            layoutDirty = false
            rig.applyLayout()
        }
        val s = state.value
        var visible = PanelVisibility.visible(s, videoReady(), transportPeek(), topWithTransport(), dialog(), alarm())
        if (directPlayback() && s !is AppState.Watching) visible = visible - PanelId.SCREEN_UI + PanelId.SCREEN_VIDEO
        if (immersive()) visible = visible - PanelId.SCREEN_VIDEO
        // What each panel should show goes to the panels, which fade toward it; an entity that is going
        // stays visible until its fade-out has run (PanelFade).
        if (visible != wanted) {
            wanted = visible
            PanelFade.publish(visible)
        }
        val entities = fade.update(visible, SystemClock.uptimeMillis())
        if (entities != shown) {
            shown = entities
            rig.applyVisibility(entities)
        }
    }
}
