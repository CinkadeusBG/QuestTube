package com.questtube.ui

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import androidx.compose.ui.unit.dp
import com.meta.spatial.uiset.input.SpatialSearchBar
import com.meta.spatial.uiset.theme.SpatialTheme
import com.meta.spatial.uiset.theme.darkSpatialColorScheme
import com.questtube.youtube.feeds.SearchFilters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Search (BRW-4): the UI Set's search bar, which brings up the system keyboard and offers voice input,
 * suggestions while you type, and the results of [query] below. [text] is hoisted so the debug `type`
 * command can type into it. Suggestions are fetched [SUGGEST_DELAY_MS] after typing stops; a new keystroke
 * cancels the wait, so typing never sends a burst.
 *
 * [filters] (issue #36) sit under the bar until there are results, and from then on at the head of the
 * results, where [results] is handed them to place: they scroll away with the list and leave it the screen.
 */
@Composable
fun SearchPage(
    query: String,
    text: MutableState<String>,
    suggest: suspend (String) -> List<String>,
    onSubmit: (String) -> Unit,
    filters: SearchFilters = SearchFilters.NONE,
    onFilters: (SearchFilters) -> Unit = {},
    results: @Composable (filterBar: @Composable () -> Unit) -> Unit,
) {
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
    val focus = LocalFocusManager.current
    // Enter, however the keyboard sends it (issue #35): the search starts and the keyboard goes away.
    fun enter() {
        focus.clearFocus()
        submit(text.value)
    }
    val filterBar: @Composable () -> Unit = { SearchFilterBar(filters, onFilters) }
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = LocalPageBackground.current) {
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 32.dp)
                        // The Enter key itself, from a keyboard that sends keys. Both halves of the press are
                        // taken here and the search starts on the release. Acting on the press let the bar give up
                        // the focus with the release still to come: on the headset it then went to the first
                        // filter button and pressed it.
                        .onPreviewKeyEvent { event ->
                            if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                            if (event.type == KeyEventType.KeyUp) enter()
                            true
                        },
                ) {
                    // The UI Set is sized for small panels. The bar is laid out at its own size and drawn three times
                    // larger, so its frame, icons and text grow together. (A larger LocalDensity scaled the text but not
                    // the frame or icons: the UI Set reads those from dimension resources, which divide by the density.)
                    // Pointer input goes through the same layer, so pointing still lines up.
                    SubmitOnEnter(::enter) {
                        SpatialTheme(colorScheme = darkSpatialColorScheme()) {
                            SpatialSearchBar(
                                modifier = Modifier.scaledUp(SEARCH_BAR_SCALE),
                                query = typed,
                                placeholder = "Search YouTube",
                                enableAudio = true,
                                onQueryChange = { new ->
                                    // The bar's field takes more than one line, so a keyboard's Enter can arrive as
                                    // a line break in the text. It never belongs in a search: it is the Enter key.
                                    text.value = SearchEntry.withoutLineBreaks(new)
                                    if (SearchEntry.hasLineBreak(new)) enter()
                                },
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
                    Column(Modifier.padding(40.dp)) {
                        filterBar()
                        Text("Type, or use the microphone, then press enter.", style = MaterialTheme.typography.bodyLarge, color = Qt.Dim,
                            modifier = Modifier.padding(top = 40.dp))
                    }
                } else {
                    Box(Modifier.fillMaxSize()) { results(filterBar) }
                }
            }
        }
    }
}

/** What the keyboard's Enter key can leave in the search bar's text (issue #35). Pure, so it is tested on the PC. */
object SearchEntry {
    fun hasLineBreak(text: String): Boolean = text.any { it == '\n' || it == '\r' }

    /** [text] on one line: a break between words becomes a space, one at an end is dropped. */
    fun withoutLineBreaks(text: String): String =
        if (!hasLineBreak(text)) text else text.replace(Regex("[\\r\\n]+"), " ").trim()

    /**
     * Tells the keyboard this is a one-line search field: its Enter key is a "search" action, not a new line.
     * The UI Set's bar asks for neither (0.15.0: a field of several lines with no action named), which is
     * the request that leaves Enter doing nothing.
     */
    fun asSearchField(info: EditorInfo) {
        info.inputType = info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE.inv()
        info.imeOptions = (info.imeOptions and (EditorInfo.IME_MASK_ACTION or EditorInfo.IME_FLAG_NO_ENTER_ACTION).inv()) or
            EditorInfo.IME_ACTION_SEARCH
    }
}

/**
 * Issue #35, "Enter key does nothing". The UI Set's search bar (0.15.0, read from its class) is a text field
 * of several lines whose only submit is the keyboard's "done" action, and it never asks the keyboard for that
 * action. So Enter either types a line break or sends an action the bar does not listen for. This wraps the
 * bar's connection to the keyboard: the field is described as a one-line search field
 * ([SearchEntry.asSearchField]) and whatever action the keyboard's Enter then sends calls [onEnter]. A line
 * break typed instead is caught where the bar reports its text, and the Enter key itself where the page
 * holds the bar.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SubmitOnEnter(onEnter: () -> Unit, content: @Composable () -> Unit) {
    val current by rememberUpdatedState(onEnter)
    val interceptor = remember {
        object : PlatformTextInputInterceptor {
            override suspend fun interceptStartInputMethod(request: PlatformTextInputMethodRequest, nextHandler: PlatformTextInputSession): Nothing =
                nextHandler.startInputMethod(object : PlatformTextInputMethodRequest {
                    override fun createInputConnection(outAttributes: EditorInfo): InputConnection {
                        val connection = request.createInputConnection(outAttributes)
                        SearchEntry.asSearchField(outAttributes)
                        return object : InputConnectionWrapper(connection, false) {
                            override fun performEditorAction(editorAction: Int): Boolean {
                                current()
                                return true
                            }
                        }
                    }
                })
        }
    }
    InterceptPlatformTextInput(interceptor, content)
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
internal const val SEARCH_BAR_SCALE = 3f

/**
 * Fills the available width, measuring the content at 1/[scale] of it, and draws it [scale] times larger
 * from its top-left corner. The layout takes the scaled size, so what follows sits below the scaled content.
 */
internal fun Modifier.scaledUp(scale: Float): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val inner = Constraints.fixedWidth((width / scale).toInt())
    val placeable = measurable.measure(inner)
    layout(width, (placeable.height * scale).toInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}
