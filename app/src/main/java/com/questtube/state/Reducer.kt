package com.questtube.state

import com.questtube.state.AppState.Browsing
import com.questtube.state.AppState.SignedOut
import com.questtube.state.AppState.Watching

/**
 * The pure reducer: state plus intent gives the next state. Intents that mean nothing in the current
 * state return it unchanged. No I/O, no Android, so every transition is tested on the PC.
 */
object Reducer {
    /** The pages that open over a playing video instead of leaving it (issues #30 and #43). */
    val OVER_VIDEO = setOf(Page.Settings, Page.Account)

    fun reduce(state: AppState, intent: Intent): AppState {
        // Losing the account ends everything, whatever is on screen.
        if (intent is Intent.TokenRejected) return SignedOut()
        // Another account comes in use: whatever was on screen belonged to the last one (P7-0).
        if (intent is Intent.AccountSwitched) return Browsing(AppState.HOME)
        return when (state) {
            is SignedOut -> signedOut(state, intent)
            is Browsing -> browsing(state, intent)
            is Watching -> watching(state, intent)
        }
    }

    private fun signedOut(state: SignedOut, intent: Intent): AppState = when (intent) {
        is Intent.CodeIssued -> SignedOut(code = intent.code)
        is Intent.SignInFailed -> SignedOut(error = intent.message)
        Intent.CodeApproved -> Browsing(AppState.HOME)
        else -> state
    }

    private fun browsing(state: Browsing, intent: Intent): AppState = when (intent) {
        is Intent.Navigate -> if (intent.page == state.page) state else Browsing(state.stack + PageEntry(intent.page))
        is Intent.Refine -> if (state.page is Page.Search && state.page != intent.page) Browsing(state.stack.dropLast(1) + PageEntry(intent.page)) else state
        Intent.GoHome -> Browsing(AppState.HOME)
        // On the first page B and Back do nothing (section 7).
        Intent.PressB, Intent.Back -> if (state.stack.size > 1) Browsing(state.stack.dropLast(1)) else state
        // A file's key is not a YouTube id: only SelectLan, which carries the file, can play one.
        is Intent.SelectVideo -> if (LanKeys.isLan(intent.videoId)) state else Watching(videoId = intent.videoId, stack = state.stack)
        is Intent.SelectLan -> Watching(videoId = intent.video.key, stack = state.stack, lan = intent.video)
        is Intent.SelectChannel -> browsing(state, Intent.Navigate(Page.Channel(intent.channelId)))
        Intent.SignOut -> SignedOut()
        Intent.AddAccount -> SignedOut()
        else -> state
    }

    private fun watching(state: Watching, intent: Intent): AppState = when (intent) {
        // With pages over the video (issues #30, #47), B and Back step back through them; from the first they
        // return to the video. With none, B shows or hides the menus, and the top bar's Back opens the page the
        // video was started from, over it.
        Intent.PressB -> if (state.over.isNotEmpty()) state.copy(over = state.over.dropLast(1)) else state.copy(menusVisible = !state.menusVisible)
        Intent.Back -> state.copy(over = if (state.over.isNotEmpty()) state.over.dropLast(1) else state.stack)
        Intent.ReturnToVideo -> if (state.over.isEmpty()) state else state.copy(over = emptyList())
        // Holding B stops the video (D7, kept at the owner's word for #47). The page on show stays on show.
        Intent.HoldB -> Browsing(wayBack(state))
        // Up next, autoplay and skips: the next video plays on behind whatever page is over it.
        is Intent.SelectVideo -> if (intent.videoId == state.videoId || LanKeys.isLan(intent.videoId)) state
            else Watching(videoId = intent.videoId, menusVisible = false, immersive = state.immersive,
                stack = if (intent.fromPage) wayBack(state) else state.stack, over = if (intent.fromPage) emptyList() else state.over)
        // The folder's next file, or a file picked in Up next or on a page. A file is never immersive.
        is Intent.SelectLan -> if (intent.video.key == state.videoId) state
            else Watching(videoId = intent.video.key, menusVisible = false, lan = intent.video,
                stack = if (intent.fromPage) wayBack(state) else state.stack, over = if (intent.fromPage) emptyList() else state.over)
        is Intent.SelectChannel -> watching(state, Intent.Navigate(Page.Channel(intent.channelId)))
        is Intent.PositionChanged -> state.copy(positionMs = intent.positionMs)
        // The top bar's Home stops the video (issue #47: the one button that does).
        Intent.GoHome -> Browsing(AppState.HOME)
        is Intent.Navigate -> navigateOver(state, intent.page)
        is Intent.Refine -> if (state.overlay is Page.Search && state.overlay != intent.page) state.copy(over = state.over.dropLast(1) + PageEntry(intent.page)) else state
        // From Account over the video (issue #43) these end the video, as they end browsing; with no Account
        // page up they mean nothing, since nothing offers them.
        Intent.SignOut, Intent.AddAccount -> if (state.overlay == Page.Account) SignedOut() else state
        else -> state
    }

    /**
     * A page asked for while watching opens over the video (issue #47). Settings and Account keep their
     * buttons' rules (issues #30, #43): the same button again closes the page, and either swaps one for the
     * other. Any other page is pushed, as when browsing.
     */
    private fun navigateOver(state: Watching, page: Page): Watching {
        val top = state.overlay
        return when {
            page in OVER_VIDEO && top == page -> state.copy(over = state.over.dropLast(1))
            page in OVER_VIDEO && top in OVER_VIDEO -> state.copy(over = state.over.dropLast(1) + PageEntry(page))
            page == top -> state
            else -> state.copy(over = state.over + PageEntry(page))
        }
    }

    /**
     * The browsing stack to keep when the video is left or replaced from a page over it: the pages browsed
     * over the video, Settings and Account aside, behind the stack it was started from (unless the browsing
     * began there, with Back). With no such pages, the stack the video was started from.
     */
    private fun wayBack(state: Watching): List<PageEntry> {
        val pages = state.over.filter { it.page !in OVER_VIDEO }
        return when {
            pages.isEmpty() -> state.stack
            pages.size >= state.stack.size && pages.subList(0, state.stack.size) == state.stack -> pages
            else -> state.stack + pages
        }
    }
}
