package com.questtube.browse

import com.questtube.state.AppState
import com.questtube.state.Page
import com.questtube.state.PageEntry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #40: the "Save to…" list opened over the card while watching stays only while that video's menus are up. */
class PlaylistDialogStaysTest {
    private val stack = listOf(PageEntry(Page.Home))
    private val home = AppState.Browsing(stack)
    private val watching = AppState.Watching(videoId = "a", menusVisible = true, stack = stack)

    @Test fun theVideoPlayingOnKeepsItOpen() {
        assertTrue(PlaylistEdits.dialogStays(watching, watching.copy(positionMs = 12_000)))
    }

    @Test fun hidingTheMenusClosesIt() {
        assertFalse(PlaylistEdits.dialogStays(watching, watching.copy(menusVisible = false)))
    }

    @Test fun settingsOverTheVideoClosesIt() {
        assertFalse(PlaylistEdits.dialogStays(watching, watching.copy(over = listOf(PageEntry(Page.Settings)))))
    }

    // Issue #47: a tile's dialog on a page over the video goes with that page, not with the video behind.
    @Test fun onAPageOverTheVideoItStaysWhileThatPageIsOnShow() {
        val onHistory = watching.copy(menusVisible = false, over = listOf(PageEntry(Page.History)))
        assertTrue(PlaylistEdits.dialogStays(onHistory, onHistory.copy(positionMs = 9_000)))
        assertTrue("the next video starts behind it", PlaylistEdits.dialogStays(onHistory, onHistory.copy(videoId = "b")))
        assertFalse(PlaylistEdits.dialogStays(onHistory, onHistory.copy(over = onHistory.over + PageEntry(Page.Liked))))
        assertFalse("back to the video", PlaylistEdits.dialogStays(onHistory, onHistory.copy(over = emptyList(), menusVisible = true)))
    }

    @Test fun theNextVideoClosesIt() {
        assertFalse(PlaylistEdits.dialogStays(watching, watching.copy(videoId = "b")))
    }

    @Test fun leavingTheVideoClosesIt() {
        assertFalse(PlaylistEdits.dialogStays(watching, home))
    }

    @Test fun startingAVideoFromAPageClosesIt() {
        assertFalse(PlaylistEdits.dialogStays(home, watching))
    }

    @Test fun browsingKeepsItOnTheSamePageOnly() {
        assertTrue(PlaylistEdits.dialogStays(home, home))
        assertFalse(PlaylistEdits.dialogStays(home, AppState.Browsing(stack + PageEntry(Page.Playlists))))
    }

    @Test fun signingOutClosesIt() {
        assertFalse(PlaylistEdits.dialogStays(watching, AppState.SignedOut()))
    }
}
