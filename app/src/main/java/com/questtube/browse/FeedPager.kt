package com.questtube.browse

import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.FeedPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What a paged list shows. [error] is set when the last request failed; nothing retries by itself. */
data class FeedState(
    val items: List<FeedItem> = emptyList(),
    val pages: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val endReached: Boolean = false,
    val title: String? = null,
) {
    val canLoadMore: Boolean get() = !loading && !endReached && error == null
}

/**
 * Pages one feed (BRW-1): the first page on [start], the next on [loadMore]. One request at a time, never a
 * retry without being asked (AGENTS.md: be gentle with YouTube). Items already shown are not shown again,
 * since TV shelves can repeat a video. [keep] filters what the page shows (home keeps videos only).
 * Pure Kotlin, so it is tested on the PC.
 */
class FeedPager(
    private val scope: CoroutineScope,
    private val name: String,
    private val load: suspend (continuation: String?) -> FeedPage,
    private val keep: (FeedItem) -> Boolean = { true },
    private val log: (String) -> Unit = {},
    /** Told of every failed request, for what the page cannot handle itself (a refused sign-in). */
    private val onError: (Exception) -> Unit = {},
) {
    private val _state = MutableStateFlow(FeedState())
    val state: StateFlow<FeedState> = _state
    private var continuation: String? = null
    private var job: Job? = null
    private val seen = HashSet<String>()

    /** Loads the first page, unless it is loaded, loading, or failed (only [retry] or [refresh] tries again). */
    fun start() {
        val s = _state.value
        if (s.pages > 0 || s.error != null || job?.isActive == true) return
        fetch(first = true)
    }

    /** Loads the next page when there is one and nothing is in flight. */
    fun loadMore() {
        val s = _state.value
        if (s.pages == 0 || !s.canLoadMore || job?.isActive == true) return
        fetch(first = false)
    }

    /** Drops what is shown and loads the first page again (refresh button, or retry after an error). */
    fun refresh() {
        job?.cancel()
        continuation = null
        seen.clear()
        _state.value = FeedState()
        fetch(first = true)
    }

    /**
     * Takes an item out of what is shown, as when a video is removed from the playlist on screen. It stays
     * counted as seen, so a later page cannot bring it back. Returns whether it was shown.
     */
    fun remove(id: String): Boolean {
        val s = _state.value
        if (s.items.none { it.id == id }) return false
        _state.value = s.copy(items = s.items.filterNot { it.id == id })
        log("$name: $id removed, ${s.items.size - 1} shown")
        return true
    }

    /**
     * Takes every shown item that [matches] out, as when you tell YouTube not to recommend a channel
     * (issue #21). They stay counted as seen. Returns how many went.
     */
    fun removeAll(matches: (FeedItem) -> Boolean): Int {
        val s = _state.value
        val left = s.items.filterNot(matches)
        val gone = s.items.size - left.size
        if (gone == 0) return 0
        _state.value = s.copy(items = left)
        log("$name: $gone removed, ${left.size} shown")
        return gone
    }

    /** After an error: tries the failed request once more, when asked. */
    fun retry() {
        val s = _state.value
        if (s.error == null || job?.isActive == true) return
        _state.value = s.copy(error = null)
        fetch(first = s.pages == 0)
    }

    private fun fetch(first: Boolean) {
        _state.value = _state.value.copy(loading = true)
        job = scope.launch {
            try {
                val page = load(if (first) null else continuation)
                val fresh = page.items.filter { keep(it) && seen.add(it.id) }
                continuation = page.continuation
                val s = _state.value
                _state.value = s.copy(
                    items = s.items + fresh,
                    pages = s.pages + 1,
                    loading = false,
                    endReached = page.continuation == null,
                    title = s.title ?: page.title,
                )
                log("$name page ${s.pages + 1} loaded: ${fresh.size} new of ${page.items.size}, ${s.items.size + fresh.size} shown" +
                    if (page.continuation == null) ", last page" else "")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.message ?: e.javaClass.simpleName)
                log("$name page ${_state.value.pages + 1} failed: ${e.javaClass.simpleName}" +
                    // A sign-in problem says which: "not signed in", "refresh failed: …". Never a token.
                    ((e as? com.questtube.youtube.auth.AuthException)?.message?.let { " ($it)" } ?: ""))
                onError(e)
            }
        }
    }
}
