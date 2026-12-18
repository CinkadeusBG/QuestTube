package com.questtube.state

import com.questtube.state.AppState.Browsing
import com.questtube.state.AppState.SignedOut
import com.questtube.state.AppState.Watching
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** One test per transition in the state diagram (`03-architecture.md` section 8), plus the rules around it. */
class ReducerTest {
    private fun reduce(s: AppState, vararg intents: Intent) = intents.fold(s) { acc, i -> Reducer.reduce(acc, i) }
    private val code = DeviceCode("https://www.google.com/device", "ABC-DEF-GHI")
    private val home = Browsing(AppState.HOME)
    private val subsScrolled = Browsing(listOf(PageEntry(Page.Home, 40), PageEntry(Page.Subscriptions, 300)))

    // [*] --> SignedOut
    @Test fun startsSignedOut() = assertEquals(SignedOut(), AppState.INITIAL)

    @Test fun signedOutShowsTheCode() = assertEquals(SignedOut(code), reduce(SignedOut(), Intent.CodeIssued(code)))

    @Test fun aFailureReplacesTheCodeWithTheReason() =
        assertEquals(SignedOut(error = "No connection"), reduce(SignedOut(code), Intent.SignInFailed("No connection")))

    @Test fun aNewCodeClearsTheError() =
        assertEquals(SignedOut(code), reduce(SignedOut(error = "x"), Intent.CodeIssued(code)))

    // SignedOut --> Browsing: code approved
    @Test fun codeApprovedOpensHome() = assertEquals(home, reduce(SignedOut(code), Intent.CodeApproved))

    @Test fun signedOutIgnoresEverythingElse() {
        val s = SignedOut(code)
        for (i in listOf(Intent.PressB, Intent.HoldB, Intent.Back, Intent.Navigate(Page.History), Intent.SelectVideo("v"), Intent.SignOut)) {
            assertSame(i.toString(), s, reduce(s, i))
        }
    }

    // Browsing --> Browsing: navigate / back
    @Test fun navigatePushes() =
        assertEquals(listOf(Page.Home, Page.Subscriptions), (reduce(home, Intent.Navigate(Page.Subscriptions)) as Browsing).stack.map { it.page })

    @Test fun navigateToTheSamePageDoesNotStack() = assertSame(home, reduce(home, Intent.Navigate(Page.Home)))

    @Test fun backPopsAndKeepsTheScroll() = assertEquals(Browsing(listOf(PageEntry(Page.Home, 40))), reduce(subsScrolled, Intent.PressB))

    @Test fun topBarBackPopsToo() = assertEquals(Browsing(listOf(PageEntry(Page.Home, 40))), reduce(subsScrolled, Intent.Back))

    @Test fun backOnTheFirstPageDoesNothing() {
        assertSame(home, reduce(home, Intent.PressB))
        assertSame(home, reduce(home, Intent.Back))
    }

    @Test fun homeButtonResetsTheStack() = assertEquals(home, reduce(subsScrolled, Intent.GoHome))

    @Test fun scrollIsSavedOnTheTopPage() =
        assertEquals(PageEntry(Page.Subscriptions, 900), (reduce(subsScrolled, Intent.Scrolled(900)) as Browsing).stack.last())

    @Test fun holdBWhileBrowsingDoesNothing() = assertSame(subsScrolled, reduce(subsScrolled, Intent.HoldB))

    // Browsing --> Watching: select video
    @Test fun selectVideoStartsWatchingWithMenusHidden() =
        assertEquals(Watching(videoId = "v1", stack = subsScrolled.stack), reduce(subsScrolled, Intent.SelectVideo("v1")))

    // Watching --> Watching: select suggested video
    @Test fun suggestedVideoReplacesTheVideoAndKeepsTheStack() {
        val w = Watching(videoId = "v1", positionMs = 5000, menusVisible = true, stack = subsScrolled.stack)
        assertEquals(Watching(videoId = "v2", stack = subsScrolled.stack), reduce(w, Intent.SelectVideo("v2")))
    }

    @Test fun selectingTheSameVideoChangesNothing() {
        val w = Watching(videoId = "v1", stack = home.stack)
        assertSame(w, reduce(w, Intent.SelectVideo("v1")))
    }

    // Watching --> Browsing: Back, or select channel
    @Test fun holdBLeavesToThePageAndScrollLeft() =
        assertEquals(subsScrolled, reduce(Watching(videoId = "v1", stack = subsScrolled.stack), Intent.HoldB))

    @Test fun topBarBackLeavesToo() =
        assertEquals(subsScrolled, reduce(Watching(videoId = "v1", menusVisible = true, stack = subsScrolled.stack), Intent.Back))

    @Test fun selectChannelLeavesToTheChannelPage() {
        val s = reduce(Watching(videoId = "v1", stack = subsScrolled.stack), Intent.SelectChannel("UC1")) as Browsing
        assertEquals(subsScrolled.stack + PageEntry(Page.Channel("UC1")), s.stack)
    }

    @Test fun selectChannelWhileBrowsingPushesIt() =
        assertEquals(Page.Channel("UC1"), (reduce(home, Intent.SelectChannel("UC1")) as Browsing).page)

    // Watching: MenusHidden <--> MenusVisible on B
    @Test fun bTogglesTheMenus() {
        val hidden = Watching(videoId = "v1", stack = home.stack)
        val visible = reduce(hidden, Intent.PressB) as Watching
        assertEquals(true, visible.menusVisible)
        assertEquals(hidden, reduce(visible, Intent.PressB))
    }

    @Test fun homeWhileWatchingLeavesToHome() =
        assertEquals(home, reduce(Watching(videoId = "v1", stack = subsScrolled.stack), Intent.GoHome))

    @Test fun searchWhileWatchingLeavesAndPushesIt() =
        assertEquals(Page.Search(""), (reduce(Watching(videoId = "v1", stack = home.stack), Intent.Navigate(Page.Search(""))) as Browsing).page)

    @Test fun positionIsTracked() =
        assertEquals(42_000L, (reduce(Watching(videoId = "v1", stack = home.stack), Intent.PositionChanged(42_000)) as Watching).positionMs)

    @Test fun positionIsIgnoredWhileBrowsing() = assertSame(home, reduce(home, Intent.PositionChanged(1)))

    // Browsing --> SignedOut: sign out / token rejected
    @Test fun signOutFromBrowsing() = assertEquals(SignedOut(), reduce(subsScrolled, Intent.SignOut))

    @Test fun tokenRejectedFromBrowsing() = assertEquals(SignedOut(), reduce(subsScrolled, Intent.TokenRejected))

    @Test fun tokenRejectedWhileWatchingEndsTheVideoToo() =
        assertEquals(SignedOut(), reduce(Watching(videoId = "v1", stack = home.stack), Intent.TokenRejected))

    @Test fun signOutIsOnlyOfferedWhileBrowsing() {
        val w = Watching(videoId = "v1", stack = home.stack)
        assertSame(w, reduce(w, Intent.SignOut))
    }

    @Test fun aFullSession() {
        val end = reduce(
            SignedOut(), Intent.CodeIssued(code), Intent.CodeApproved,
            Intent.Navigate(Page.Subscriptions), Intent.Scrolled(120), Intent.SelectVideo("v1"),
            Intent.PressB, Intent.SelectVideo("v2"), Intent.HoldB, Intent.PressB,
        )
        assertEquals(home, end)
    }
}
