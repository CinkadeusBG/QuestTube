package com.questtube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.meta.spatial.uiset.input.SpatialSearchBar
import com.meta.spatial.uiset.theme.SpatialTheme
import com.meta.spatial.uiset.theme.darkSpatialColorScheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Search (BRW-4): the UI Set's search bar, which brings up the system keyboard and offers voice input,
 * suggestions while you type, and the results of [query] below. [text] is hoisted so the debug `type`
 * command can type into it. Suggestions are fetched [SUGGEST_DELAY_MS] after typing stops; a new keystroke
 * cancels the wait, so typing never sends a burst. Each change of [focusRequests] past 0 focuses the bar and
 * asks for the keyboard, as a click on it would (the debug `focus-search` command).
 */
@Composable
fun SearchPage(
    query: String,
    text: MutableState<String>,
    suggest: suspend (String) -> List<String>,
    onSubmit: (String) -> Unit,
    focusRequests: Int = 0,
    results: @Composable () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focusRequests) {
        if (focusRequests > 0) { focus.requestFocus(); keyboard?.show() }
    }
    var suggestions by remember { mutableStateOf(emptyList<String>()) }
    val typed = text.value
    // Keyed on the query too: a new search clears what was suggested for the old one.
    LaunchedEffect(typed, query) {
        if (typed.isBlank() || typed == query) { suggestions = emptyList(); return@LaunchedEffect }
        delay(SUGGEST_DELAY_MS)
        suggestions = try { suggest(typed) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
    }
    fun submit(q: String) {
        val clean = q.trim()
        if (clean.isEmpty()) return
        suggestions = emptyList()
        text.value = clean
        onSubmit(clean)
    }
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Background) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 32.dp)) {
                    // The UI Set is sized for small panels. A larger local density scales the bar's layout, text and
                    // hit area together, so it matches the rest of this 3 m screen and pointing still lines up.
                    val d = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(d.density * SEARCH_BAR_SCALE, d.fontScale)) {
                        SpatialTheme(colorScheme = darkSpatialColorScheme()) {
                            SpatialSearchBar(
                                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                                query = typed,
                                placeholder = "Search YouTube",
                                enableAudio = true,
                                onQueryChange = { text.value = it },
                                onQuerySubmit = ::submit,
                            )
                        }
                    }
                }
                if (suggestions.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 12.dp)) {
                        for (s in suggestions.take(8)) SuggestionRow(s) { submit(s) }
                    }
                } else if (query.isBlank()) {
                    Text("Type, or use the microphone, then press enter.", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim,
                        modifier = Modifier.padding(40.dp))
                } else {
                    Box(Modifier.fillMaxSize()) { results() }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(label: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        color = Qt.Text,
        modifier = Modifier.fillMaxWidth()
            .background(if (hovered) Qt.Raised else Qt.Background, Qt.Corner)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
    )
}

const val SUGGEST_DELAY_MS = 300L
private const val SEARCH_BAR_SCALE = 3f
