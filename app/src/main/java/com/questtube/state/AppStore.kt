package com.questtube.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one store. Call [dispatch] on the main thread. Panels collect [state]; [onTransition] lets the
 * app react to a change (start playback, stop it, log).
 */
class AppStore(initial: AppState = AppState.INITIAL) {
    private val mutable = MutableStateFlow(initial)
    val state: StateFlow<AppState> = mutable.asStateFlow()

    var onTransition: ((from: AppState, intent: Intent, to: AppState) -> Unit)? = null

    fun dispatch(intent: Intent) {
        val from = mutable.value
        val to = Reducer.reduce(from, intent)
        if (to == from) return
        mutable.value = to
        onTransition?.invoke(from, intent, to)
    }
}
