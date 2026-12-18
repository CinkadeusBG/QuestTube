package com.questtube.browse

import com.questtube.youtube.watch.Comment
import com.questtube.youtube.watch.CommentPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What the comments list shows. */
data class CommentsView(
    val comments: List<Comment> = emptyList(),
    val pages: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val endReached: Boolean = false,
)

/**
 * Pages a video's comments (P5-3), starting from the `next` response's [firstPage] token. Same rules as
 * [FeedPager]: one request at a time, nothing retried unless asked, comments shown once.
 */
class CommentPager(
    private val scope: CoroutineScope,
    private val firstPage: String,
    private val load: suspend (continuation: String) -> CommentPage,
    private val log: (String) -> Unit = {},
) {
    private val _state = MutableStateFlow(CommentsView())
    val state: StateFlow<CommentsView> = _state
    private var continuation: String? = firstPage
    private var job: Job? = null
    private val seen = HashSet<String>()

    /** The first page, unless loaded, loading or failed. */
    fun start() {
        val s = _state.value
        if (s.pages > 0 || s.error != null || job?.isActive == true) return
        fetch()
    }

    /** The next page, when there is one and nothing is in flight. */
    fun loadMore() {
        val s = _state.value
        if (s.pages == 0 || s.loading || s.endReached || s.error != null || job?.isActive == true) return
        fetch()
    }

    /** After an error, when asked: the failed request once more. */
    fun retry() {
        val s = _state.value
        if (s.error == null || job?.isActive == true) return
        _state.value = s.copy(error = null)
        fetch()
    }

    private fun fetch() {
        val token = continuation ?: return
        _state.value = _state.value.copy(loading = true)
        job = scope.launch {
            try {
                val page = load(token)
                val fresh = page.comments.filter { seen.add(it.id) }
                continuation = page.continuation
                val s = _state.value
                _state.value = s.copy(
                    comments = s.comments + fresh, pages = s.pages + 1, loading = false,
                    endReached = page.continuation == null,
                )
                log("comments page ${s.pages + 1} loaded: ${fresh.size} new, ${s.comments.size + fresh.size} shown" +
                    if (page.continuation == null) ", last page" else "")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.message ?: e.javaClass.simpleName)
                log("comments page ${_state.value.pages + 1} failed: ${e.javaClass.simpleName}")
            }
        }
    }
}
