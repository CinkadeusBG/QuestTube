package com.questtube.browse

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import com.questtube.state.AppState
import com.questtube.youtube.actions.PlaylistOption
import com.questtube.youtube.actions.YouTubeActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The "Save to playlist" dialog for one video: its playlists once loaded, and the rows being written. */
data class PlaylistDialog(
    val videoId: String,
    val title: String,
    val options: List<PlaylistOption>? = null,
    val failed: Boolean = false,
    val pending: Set<String> = emptySet(),
    val notice: String? = null,
)

/**
 * The thumbnail buttons (issues #6, #7): Watch later on or off, and the dialog that adds a video to or takes
 * it off any of the account's playlists. Each press shows at once and sends one write; on failure it goes
 * back and says so. Nothing is retried, and a press on a write in flight is ignored.
 */
class PlaylistEdits(
    private val scope: CoroutineScope,
    private val actions: () -> YouTubeActions,
    private val log: (String) -> Unit,
    /** [videoId] was added to or removed from a playlist, and YouTube said yes. */
    private val onChanged: (playlistId: String, videoId: String, added: Boolean) -> Unit,
    private val onError: (Exception) -> Unit,
) {
    /** What the app knows of Watch later, by video ID. Absent means it does not know. */
    val watchLater = mutableStateMapOf<String, Boolean>()
    private val savingWatchLater = mutableStateMapOf<String, Unit>()
    /**
     * What this session wrote, by playlist and video. YouTube's playlist list lags a write by some seconds
     * (seen 18 Dec 2026: a video taken off Watch later still showed as in it 6 s later), so these win.
     */
    private val written = HashMap<Pair<String, String>, Boolean>()
    val dialog = mutableStateOf<PlaylistDialog?>(null)
    /** A failed thumbnail press, shown on the page until the next press. */
    val notice = mutableStateOf<String?>(null)

    fun busy(videoId: String) = videoId in savingWatchLater

    /** Records Watch later's state for videos the app has seen in it or written. */
    fun know(videoId: String, saved: Boolean) { watchLater[videoId] = saved }

    /** The details panel's Save button wrote Watch later. */
    fun wrote(videoId: String, saved: Boolean) { know(videoId, saved); written[YouTubeActions.WATCH_LATER to videoId] = saved }

    /** Another account: nothing known carries over. */
    fun forget() { watchLater.clear(); written.clear(); dialog.value = null }

    /**
     * The clock on a thumbnail. Not knowing whether the video is saved, it reads the playlist list once
     * first, so a saved video is never added twice.
     */
    fun toggleWatchLater(videoId: String) {
        if (busy(videoId)) return
        savingWatchLater[videoId] = Unit
        notice.value = null
        scope.launch {
            val before = watchLater[videoId]
            try {
                val saved = before ?: actions().playlistOptions(videoId)
                    .firstOrNull { it.playlistId == YouTubeActions.WATCH_LATER }?.contains ?: false
                watchLater[videoId] = !saved
                written[YouTubeActions.WATCH_LATER to videoId] = !saved
                if (saved) actions().removeFromWatchLater(videoId) else actions().saveToWatchLater(videoId)
                log("$videoId: Watch later ${if (saved) "off" else "on"}")
                onChanged(YouTubeActions.WATCH_LATER, videoId, !saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("$videoId: Watch later change failed: ${e.javaClass.simpleName}: ${e.message}")
                written.remove(YouTubeActions.WATCH_LATER to videoId)
                if (before == null) watchLater.remove(videoId) else watchLater[videoId] = before
                notice.value = "Couldn't change Watch later. Nothing changed."
                onError(e)
            } finally {
                savingWatchLater.remove(videoId)
            }
        }
    }

    /** The playlist button on a thumbnail: opens the dialog and loads the account's playlists. */
    fun openDialog(videoId: String, title: String) {
        dialog.value = PlaylistDialog(videoId, title)
        notice.value = null
        scope.launch {
            try {
                val options = actions().playlistOptions(videoId).map { o -> written[o.playlistId to videoId]?.let { o.copy(contains = it) } ?: o }
                options.firstOrNull { it.playlistId == YouTubeActions.WATCH_LATER }?.let { watchLater[videoId] = it.contains }
                update(videoId) { it.copy(options = options) }
                log("$videoId: ${options.size} playlists offered")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("$videoId: playlists failed: ${e.javaClass.simpleName}")
                update(videoId) { it.copy(failed = true) }
                onError(e)
            }
        }
    }

    fun closeDialog(): Boolean = (dialog.value != null).also { dialog.value = null }

    /** A row of the dialog: adds the video to that playlist, or takes it off. */
    fun toggle(playlistId: String) {
        val d = dialog.value ?: return
        val option = d.options?.firstOrNull { it.playlistId == playlistId } ?: return
        if (playlistId in d.pending) return
        val on = !option.contains
        val videoId = d.videoId
        update(videoId) { it.withRow(playlistId, on).copy(pending = it.pending + playlistId, notice = null) }
        if (playlistId == YouTubeActions.WATCH_LATER) watchLater[videoId] = on
        scope.launch {
            try {
                written[playlistId to videoId] = on
                if (on) actions().addToPlaylist(playlistId, videoId) else actions().removeFromPlaylist(playlistId, videoId)
                log("$videoId: ${if (on) "added to" else "removed from"} $playlistId")
                onChanged(playlistId, videoId, on)
                update(videoId) { it.copy(pending = it.pending - playlistId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("$videoId: $playlistId change failed: ${e.javaClass.simpleName}: ${e.message}")
                written[playlistId to videoId] = !on
                if (playlistId == YouTubeActions.WATCH_LATER) watchLater[videoId] = !on
                update(videoId) {
                    it.withRow(playlistId, !on).copy(pending = it.pending - playlistId,
                        notice = "Couldn't change \u201c${option.title}\u201d. Nothing changed.")
                }
                onError(e)
            }
        }
    }

    private fun PlaylistDialog.withRow(playlistId: String, on: Boolean) =
        copy(options = options?.map { if (it.playlistId == playlistId) it.copy(contains = on) else it })

    /** Changes the dialog only while it is still open on [videoId]. */
    private fun update(videoId: String, change: (PlaylistDialog) -> PlaylistDialog) {
        dialog.value?.takeIf { it.videoId == videoId }?.let { dialog.value = change(it) }
    }

    companion object {
        /**
         * Whether a dialog open over [from] stays open in [to]. It goes with the page it was opened over.
         * While watching (issue #40) it stays while the same video plays with its menus up and nothing over
         * it: the position moving every second changes nothing. On a page over a video (issue #47) it stays
         * while that page is on show, even when the next video starts behind it.
         */
        fun dialogStays(from: AppState, to: AppState): Boolean = when (to) {
            is AppState.Browsing -> (from as? AppState.Browsing)?.page == to.page
            is AppState.Watching -> {
                val was = from as? AppState.Watching
                if (to.overlay != null) was?.overlay == to.overlay
                else was?.videoId == to.videoId && was.overlay == null && to.menusVisible
            }
            else -> false
        }
    }
}
