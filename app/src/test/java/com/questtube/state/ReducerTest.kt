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
    private val subs = Browsing(listOf(PageEntry(Page.Home), PageEntry(Page.Subscriptions)))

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

    @Test fun backPops() = assertEquals(Browsing(listOf(PageEntry(Page.Home))), reduce(subs, Intent.PressB))

    @Test fun topBarBackPopsToo() = assertEquals(Browsing(listOf(PageEntry(Page.Home))), reduce(subs, Intent.Back))

    @Test fun backOnTheFirstPageDoesNothing() {
        assertSame(home, reduce(home, Intent.PressB))
        assertSame(home, reduce(home, Intent.Back))
    }

    @Test fun homeButtonResetsTheStack() = assertEquals(home, reduce(subs, Intent.GoHome))


    @Test fun holdBWhileBrowsingDoesNothing() = assertSame(subs, reduce(subs, Intent.HoldB))

    // Browsing --> Watching: select video
    @Test fun selectVideoStartsWatchingWithMenusHidden() =
        assertEquals(Watching(videoId = "v1", stack = subs.stack), reduce(subs, Intent.SelectVideo("v1")))

    // Watching --> Watching: select suggested video
    @Test fun suggestedVideoReplacesTheVideoAndKeepsTheStack() {
        val w = Watching(videoId = "v1", positionMs = 5000, menusVisible = true, stack = subs.stack)
        assertEquals(Watching(videoId = "v2", stack = subs.stack), reduce(w, Intent.SelectVideo("v2")))
    }

    @Test fun selectingTheSameVideoChangesNothing() {
        val w = Watching(videoId = "v1", stack = home.stack)
        assertSame(w, reduce(w, Intent.SelectVideo("v1")))
    }

    // Watching --> Browsing: Back, or select channel
    @Test fun holdBLeavesToThePageAndScrollLeft() =
        assertEquals(subs, reduce(Watching(videoId = "v1", stack = subs.stack), Intent.HoldB))

    @Test fun topBarBackLeavesToo() =
        assertEquals(subs, reduce(Watching(videoId = "v1", menusVisible = true, stack = subs.stack), Intent.Back))

    @Test fun selectChannelLeavesToTheChannelPage() {
        val s = reduce(Watching(videoId = "v1", stack = subs.stack), Intent.SelectChannel("UC1")) as Browsing
        assertEquals(subs.stack + PageEntry(Page.Channel("UC1")), s.stack)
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
        assertEquals(home, reduce(Watching(videoId = "v1", stack = subs.stack), Intent.GoHome))

    @Test fun searchWhileWatchingLeavesAndPushesIt() =
        assertEquals(Page.Search(""), (reduce(Watching(videoId = "v1", stack = home.stack), Intent.Navigate(Page.Search(""))) as Browsing).page)

    @Test fun positionIsTracked() =
        assertEquals(42_000L, (reduce(Watching(videoId = "v1", stack = home.stack), Intent.PositionChanged(42_000)) as Watching).positionMs)

    @Test fun positionIsIgnoredWhileBrowsing() = assertSame(home, reduce(home, Intent.PositionChanged(1)))

    // Browsing --> SignedOut: sign out / token rejected
    @Test fun signOutFromBrowsing() = assertEquals(SignedOut(), reduce(subs, Intent.SignOut))

    @Test fun tokenRejectedFromBrowsing() = assertEquals(SignedOut(), reduce(subs, Intent.TokenRejected))

    @Test fun tokenRejectedWhileWatchingEndsTheVideoToo() =
        assertEquals(SignedOut(), reduce(Watching(videoId = "v1", stack = home.stack), Intent.TokenRejected))

    @Test fun addAccountFromBrowsingAsksForACode() = assertEquals(SignedOut(), reduce(subs, Intent.AddAccount))

    @Test fun addAccountIsOnlyOfferedWhileBrowsing() {
        val w = Watching(videoId = "v1", stack = home.stack)
        assertSame(w, reduce(w, Intent.AddAccount))
    }

    @Test fun accountSwitchedStartsAtHomeFromAnyState() {
        assertEquals(home, reduce(subs, Intent.AccountSwitched))
        assertEquals(home, reduce(Watching(videoId = "v1", stack = subs.stack), Intent.AccountSwitched))
        assertEquals(home, reduce(SignedOut(), Intent.AccountSwitched))
    }

    @Test fun signOutIsOnlyOfferedWhileBrowsing() {
        val w = Watching(videoId = "v1", stack = home.stack)
        assertSame(w, reduce(w, Intent.SignOut))
    }

    @Test fun aFullSession() {
        val end = reduce(
            SignedOut(), Intent.CodeIssued(code), Intent.CodeApproved,
            Intent.Navigate(Page.Subscriptions), Intent.SelectVideo("v1"),
            Intent.PressB, Intent.SelectVideo("v2"), Intent.HoldB, Intent.PressB,
        )
        assertEquals(home, end)
    }

    // ---- Issue #30: Settings while watching opens over the video ----

    private val watchingV1 = Watching(videoId = "v1", positionMs = 7000, menusVisible = true, stack = subs.stack)

    @Test fun settingsWhileWatchingKeepsTheVideo() {
        val s = reduce(watchingV1, Intent.Navigate(Page.Settings))
        assertEquals(watchingV1.copy(overlay = Page.Settings), s)
    }

    @Test fun theCogAgainClosesSettingsOverTheVideo() =
        assertEquals(watchingV1, reduce(watchingV1, Intent.Navigate(Page.Settings), Intent.Navigate(Page.Settings)))

    @Test fun bAndBackCloseSettingsAndLeaveTheVideoAsItWas() {
        val open = watchingV1.copy(overlay = Page.Settings)
        assertEquals(watchingV1, reduce(open, Intent.PressB))
        assertEquals(watchingV1, reduce(open, Intent.Back))
        // Once closed they mean what they always did.
        assertEquals(watchingV1.copy(menusVisible = false), reduce(open, Intent.PressB, Intent.PressB))
        assertEquals(subs, reduce(open, Intent.Back, Intent.Back))
    }

    @Test fun holdingBStillLeavesTheVideoFromSettings() =
        assertEquals(subs, reduce(watchingV1.copy(overlay = Page.Settings), Intent.HoldB))

    @Test fun theNextVideoPlaysOnBehindOpenSettings() {
        val next = reduce(watchingV1.copy(overlay = Page.Settings), Intent.SelectVideo("v2")) as Watching
        assertEquals("v2", next.videoId)
        assertEquals(Page.Settings, next.overlay)
    }

    @Test fun otherPagesStillLeaveTheVideo() {
        val open = watchingV1.copy(overlay = Page.Settings)
        assertEquals(Page.Network, (reduce(open, Intent.Navigate(Page.Network)) as Browsing).page)
        assertEquals(home, reduce(open, Intent.GoHome))
    }

    // ---- Issue #43: Account while watching opens over the video too ----

    @Test fun accountWhileWatchingKeepsTheVideo() =
        assertEquals(watchingV1.copy(overlay = Page.Account), reduce(watchingV1, Intent.Navigate(Page.Account)))

    @Test fun theAccountButtonAgainClosesIt() =
        assertEquals(watchingV1, reduce(watchingV1, Intent.Navigate(Page.Account), Intent.Navigate(Page.Account)))

    @Test fun theCogAndTheAccountButtonSwapThePageOverTheVideo() {
        assertEquals(watchingV1.copy(overlay = Page.Account), reduce(watchingV1.copy(overlay = Page.Settings), Intent.Navigate(Page.Account)))
        assertEquals(watchingV1.copy(overlay = Page.Settings), reduce(watchingV1.copy(overlay = Page.Account), Intent.Navigate(Page.Settings)))
    }

    @Test fun bAndBackCloseAccountAndLeaveTheVideoAsItWas() {
        val open = watchingV1.copy(overlay = Page.Account)
        assertEquals(watchingV1, reduce(open, Intent.PressB))
        assertEquals(watchingV1, reduce(open, Intent.Back))
    }

    @Test fun signingOutOrAddingAnAccountFromOverTheVideoEndsIt() {
        val open = watchingV1.copy(overlay = Page.Account)
        assertEquals(AppState.SignedOut(), reduce(open, Intent.SignOut))
        assertEquals(AppState.SignedOut(), reduce(open, Intent.AddAccount))
    }

    @Test fun helpFromAccountOverTheVideoLeavesIt() =
        assertEquals(Page.Diagnostics, (reduce(watchingV1.copy(overlay = Page.Account), Intent.Navigate(Page.Diagnostics)) as Browsing).page)

    @Test fun accountWhileBrowsingIsStillAPage() =
        assertEquals(Page.Account, (reduce(subs, Intent.Navigate(Page.Account)) as Browsing).page)

    // Issue #36: a filter change replaces the search page; it is not one more step for Back.
    private val vr180 = com.questtube.youtube.feeds.SearchFilters(format = com.questtube.youtube.feeds.SearchFormat.VR180)

    @Test fun aFilterChangeReplacesTheSearchPage() {
        val searching = reduce(subs, Intent.Navigate(Page.Search("cats"))) as Browsing
        val refined = reduce(searching, Intent.Refine(Page.Search("cats", vr180))) as Browsing
        assertEquals(Page.Search("cats", vr180), refined.page)
        assertEquals("no deeper than before", searching.stack.size, refined.stack.size)
        assertEquals("Back leaves the search", subs, reduce(refined, Intent.Back))
    }

    @Test fun theSameWordsWithOtherFiltersAreAnotherPage() {
        val searching = reduce(home, Intent.Navigate(Page.Search("cats"))) as Browsing
        assertEquals(3, (reduce(searching, Intent.Navigate(Page.Search("cats", vr180))) as Browsing).stack.size)
    }

    @Test fun aFilterChangeAwayFromSearchDoesNothing() {
        assertSame(subs, reduce(subs, Intent.Refine(Page.Search("cats", vr180))))
        val watching = Watching(videoId = "v1", stack = home.stack)
        assertSame(watching, reduce(watching, Intent.Refine(Page.Search("cats", vr180))))
    }

    @Test fun settingsWhileBrowsingIsStillAPage() =
        assertEquals(Page.Settings, (reduce(subs, Intent.Navigate(Page.Settings)) as Browsing).page)
}
