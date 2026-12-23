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
        // With Settings open over the video (issue #30), B and Back close it and nothing else.
        Intent.PressB -> if (state.overlay != null) state.copy(overlay = null) else state.copy(menusVisible = !state.menusVisible)
        Intent.Back -> if (state.overlay != null) state.copy(overlay = null) else Browsing(state.stack)
        // Leaving keeps the browsing stack, so Back lands on the page and scroll position left behind.
        Intent.HoldB -> Browsing(state.stack)
        // The next video keeps Settings open if it was: Up next and autoplay go on behind it.
        is Intent.SelectVideo -> if (intent.videoId == state.videoId || LanKeys.isLan(intent.videoId)) state
            else Watching(videoId = intent.videoId, menusVisible = false, immersive = state.immersive, stack = state.stack, overlay = state.overlay)
        // The folder's next file, or a file picked in Up next. A file is never immersive.
        is Intent.SelectLan -> if (intent.video.key == state.videoId) state
            else Watching(videoId = intent.video.key, menusVisible = false, stack = state.stack, overlay = state.overlay, lan = intent.video)
        is Intent.SelectChannel -> browsing(Browsing(state.stack), Intent.Navigate(Page.Channel(intent.channelId)))
        is Intent.PositionChanged -> state.copy(positionMs = intent.positionMs)
        // The top bar works while watching too: it leaves the video for the page asked for.
        Intent.GoHome -> Browsing(AppState.HOME)
        // Issue #30: Settings opens over the video, which plays on. The cog again closes it. Issue #43: the
        // account button does the same for Account; either button swaps one page over the video for the other.
        is Intent.Navigate -> if (intent.page in OVER_VIDEO) state.copy(overlay = if (state.overlay == intent.page) null else intent.page)
            else browsing(Browsing(state.stack), intent)
        // From Account over the video (issue #43) these end the video, as they end browsing; with no Account
        // page up they mean nothing, since nothing offers them.
        Intent.SignOut, Intent.AddAccount -> if (state.overlay == Page.Account) SignedOut() else state
        else -> state
    }
}
