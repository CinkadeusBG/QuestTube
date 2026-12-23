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

    // Watching --> Browsing: hold B (D7), or the top bar's Home
    @Test fun holdBLeavesToThePageAndScrollLeft() =
        assertEquals(subs, reduce(Watching(videoId = "v1", stack = subs.stack), Intent.HoldB))

    // Issue #47: the top bar's Back opens the page left behind over the video, which plays on.
    @Test fun topBarBackOpensThePageLeftBehindOverTheVideo() {
        val w = Watching(videoId = "v1", menusVisible = true, stack = subs.stack)
        assertEquals(w.copy(over = subs.stack), reduce(w, Intent.Back))
    }

    @Test fun selectChannelOpensTheChannelOverTheVideo() {
        val w = Watching(videoId = "v1", stack = subs.stack)
        assertEquals(w.copy(over = listOf(PageEntry(Page.Channel("UC1")))), reduce(w, Intent.SelectChannel("UC1")))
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

    @Test fun searchWhileWatchingOpensOverTheVideo() {
        val s = reduce(Watching(videoId = "v1", stack = home.stack), Intent.Navigate(Page.Search(""))) as Watching
        assertEquals("v1", s.videoId)
        assertEquals(Page.Search(""), s.overlay)
    }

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
    private fun Watching.withOver(vararg pages: Page) = copy(over = pages.map(::PageEntry))

    @Test fun settingsWhileWatchingKeepsTheVideo() {
        val s = reduce(watchingV1, Intent.Navigate(Page.Settings))
        assertEquals(watchingV1.withOver(Page.Settings), s)
    }

    @Test fun theCogAgainClosesSettingsOverTheVideo() =
        assertEquals(watchingV1, reduce(watchingV1, Intent.Navigate(Page.Settings), Intent.Navigate(Page.Settings)))

    @Test fun bAndBackCloseSettingsAndLeaveTheVideoAsItWas() {
        val open = watchingV1.withOver(Page.Settings)
        assertEquals(watchingV1, reduce(open, Intent.PressB))
        assertEquals(watchingV1, reduce(open, Intent.Back))
        // Once closed they mean what they always did.
        assertEquals(watchingV1.copy(menusVisible = false), reduce(open, Intent.PressB, Intent.PressB))
        assertEquals(watchingV1.copy(over = subs.stack), reduce(open, Intent.Back, Intent.Back))
    }

    @Test fun holdingBStillLeavesTheVideoFromSettings() =
        assertEquals(subs, reduce(watchingV1.withOver(Page.Settings), Intent.HoldB))

    @Test fun theNextVideoPlaysOnBehindOpenSettings() {
        val next = reduce(watchingV1.withOver(Page.Settings), Intent.SelectVideo("v2")) as Watching
        assertEquals("v2", next.videoId)
        assertEquals(Page.Settings, next.overlay)
    }

    @Test fun otherPagesOpenOverSettingsAndHomeStillStops() {
        val open = watchingV1.withOver(Page.Settings)
        assertEquals(watchingV1.withOver(Page.Settings, Page.Network), reduce(open, Intent.Navigate(Page.Network)))
        assertEquals(home, reduce(open, Intent.GoHome))
    }

    // ---- Issue #43: Account while watching opens over the video too ----

    @Test fun accountWhileWatchingKeepsTheVideo() =
        assertEquals(watchingV1.withOver(Page.Account), reduce(watchingV1, Intent.Navigate(Page.Account)))

    @Test fun theAccountButtonAgainClosesIt() =
        assertEquals(watchingV1, reduce(watchingV1, Intent.Navigate(Page.Account), Intent.Navigate(Page.Account)))

    @Test fun theCogAndTheAccountButtonSwapThePageOverTheVideo() {
        assertEquals(watchingV1.withOver(Page.Account), reduce(watchingV1.withOver(Page.Settings), Intent.Navigate(Page.Account)))
        assertEquals(watchingV1.withOver(Page.Settings), reduce(watchingV1.withOver(Page.Account), Intent.Navigate(Page.Settings)))
    }

    @Test fun bAndBackCloseAccountAndLeaveTheVideoAsItWas() {
        val open = watchingV1.withOver(Page.Account)
        assertEquals(watchingV1, reduce(open, Intent.PressB))
        assertEquals(watchingV1, reduce(open, Intent.Back))
    }

    @Test fun signingOutOrAddingAnAccountFromOverTheVideoEndsIt() {
        val open = watchingV1.withOver(Page.Account)
        assertEquals(AppState.SignedOut(), reduce(open, Intent.SignOut))
        assertEquals(AppState.SignedOut(), reduce(open, Intent.AddAccount))
    }

    @Test fun helpFromAccountOverTheVideoOpensOverItToo() =
        assertEquals(watchingV1.withOver(Page.Account, Page.Diagnostics), reduce(watchingV1.withOver(Page.Account), Intent.Navigate(Page.Diagnostics)))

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

    // ---- Issue #47: browsing while a video plays ----

    private val bare = watchingV1.copy(menusVisible = false)

    @Test fun pagesOverTheVideoStackAndStepBackToIt() {
        val s = reduce(bare, Intent.Navigate(Page.History), Intent.Navigate(Page.WatchLater))
        assertEquals(bare.withOver(Page.History, Page.WatchLater), s)
        assertEquals(bare.withOver(Page.History), reduce(s, Intent.PressB))
        assertEquals("B from the first page returns to the video", bare, reduce(s, Intent.PressB, Intent.Back))
    }

    @Test fun theSamePageAgainDoesNotStack() =
        assertEquals(bare.withOver(Page.History), reduce(bare, Intent.Navigate(Page.History), Intent.Navigate(Page.History)))

    @Test fun backToVideoClosesEveryPageAtOnce() {
        val s = reduce(bare, Intent.Back, Intent.Navigate(Page.History), Intent.Navigate(Page.Settings))
        assertEquals(bare, reduce(s, Intent.ReturnToVideo))
        assertSame(bare, reduce(bare, Intent.ReturnToVideo))
    }

    @Test fun settingsOverABrowsedPageClosesBackToThatPage() {
        val s = reduce(bare, Intent.Navigate(Page.History), Intent.Navigate(Page.Settings))
        assertEquals(bare.withOver(Page.History, Page.Settings), s)
        assertEquals(bare.withOver(Page.History), reduce(s, Intent.Navigate(Page.Settings)))
        assertEquals(bare.withOver(Page.History, Page.Account), reduce(s, Intent.Navigate(Page.Account)))
    }

    @Test fun aTilePickedOverTheVideoPlaysAndItsPageIsTheWayBack() {
        val s = reduce(bare, Intent.Navigate(Page.History), Intent.SelectVideo("v2", fromPage = true)) as Watching
        assertEquals("v2", s.videoId)
        assertEquals(emptyList<PageEntry>(), s.over)
        assertEquals(subs.stack + PageEntry(Page.History), s.stack)
        assertEquals(Page.History, (reduce(s, Intent.Back) as Watching).overlay)
    }

    @Test fun aTilePickedFromThePageLeftBehindDoesNotRepeatIt() {
        val s = reduce(bare, Intent.Back, Intent.SelectVideo("v2", fromPage = true)) as Watching
        assertEquals(subs.stack, s.stack)
    }

    @Test fun autoplayBehindAPagePlaysOnAndKeepsThePage() {
        val s = reduce(bare, Intent.Navigate(Page.History), Intent.SelectVideo("v2")) as Watching
        assertEquals("v2", s.videoId)
        assertEquals(Page.History, s.overlay)
        assertEquals(subs.stack, s.stack)
    }

    @Test fun aFilePickedOverTheVideoReplacesItToo() {
        val file = LanVideo(key = LanKeys.of("srv", "f1"), serverId = "srv", objectId = "f1", title = "f", url = "http://h/f")
        val s = reduce(bare, Intent.Navigate(Page.Network), Intent.SelectLan(file, fromPage = true)) as Watching
        assertEquals(file.key, s.videoId)
        assertEquals(emptyList<PageEntry>(), s.over)
        assertEquals(subs.stack + PageEntry(Page.Network), s.stack)
    }

    @Test fun aFilterChangeOverTheVideoReplacesTheSearchPage() {
        val searching = reduce(bare, Intent.Navigate(Page.Search("cats"))) as Watching
        val refined = reduce(searching, Intent.Refine(Page.Search("cats", vr180))) as Watching
        assertEquals(bare.withOver(Page.Search("cats", vr180)), refined)
        assertEquals("Back leaves the search", bare, reduce(refined, Intent.Back))
    }

    @Test fun holdingBOverAPageStopsAndKeepsThePageOnShow() {
        val s = reduce(bare, Intent.Navigate(Page.History), Intent.Navigate(Page.Settings))
        assertEquals(Browsing(subs.stack + PageEntry(Page.History)), reduce(s, Intent.HoldB))
    }

    @Test fun onlyHomeAndHoldBStopTheVideo() {
        for (i in listOf(Intent.Back, Intent.PressB, Intent.Navigate(Page.History), Intent.Navigate(Page.Search("x")),
            Intent.SelectChannel("UC1"), Intent.Navigate(Page.Network), Intent.Navigate(Page.Shorts))) {
            assertEquals(i.toString(), true, reduce(bare, i) is Watching)
        }
        assertEquals(home, reduce(bare, Intent.Navigate(Page.History), Intent.GoHome))
    }
}
