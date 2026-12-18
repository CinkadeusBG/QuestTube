package com.questtube.state

import org.junit.Assert.assertEquals
import org.junit.Test

class AppStoreTest {
    @Test fun dispatchMovesTheStateAndReportsOnlyRealChanges() {
        val store = AppStore()
        val seen = mutableListOf<Intent>()
        store.onTransition = { _, i, _ -> seen += i }
        store.dispatch(Intent.PressB) // nothing to do while signed out
        store.dispatch(Intent.CodeApproved)
        store.dispatch(Intent.PressB) // first page: nothing
        assertEquals(AppState.Browsing(AppState.HOME), store.state.value)
        assertEquals(listOf<Intent>(Intent.CodeApproved), seen)
    }
}
