package com.questtube.browse

import com.questtube.youtube.feeds.FeedItem
import com.questtube.youtube.feeds.FeedPage
import com.questtube.youtube.feeds.PlaylistItem
import com.questtube.youtube.feeds.VideoItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedPagerTest {
    private fun v(id: String) = VideoItem(id, "t$id", null, null, null, null, null)

    @Test fun pagesInOrderSkipsRepeatsAndStopsAtTheEnd() = runBlocking {
        val calls = mutableListOf<String?>()
        val pages = mapOf<String?, FeedPage>(
            null to FeedPage(listOf(v("a"), v("b")), "c1", title = "Home"),
            "c1" to FeedPage(listOf(v("b"), v("c")), null),
        )
        val p = FeedPager(this, "home", { c -> calls += c; pages.getValue(c) })
        p.start(); yield(); yield()
        p.loadMore(); yield(); yield()
        p.loadMore(); yield() // last page reached: no request
        val s = p.state.value
        assertEquals(listOf(null, "c1"), calls)
        assertEquals(listOf("a", "b", "c"), s.items.map(FeedItem::id))
        assertEquals(2, s.pages)
        assertTrue(s.endReached)
        assertEquals("Home", s.title)
    }

    @Test fun aRemovedItemLeavesAndALaterPageCannotBringItBack() = runBlocking {
        val pages = mapOf<String?, FeedPage>(
            null to FeedPage(listOf(v("a"), v("b")), "c1"),
            "c1" to FeedPage(listOf(v("a"), v("c")), null),
        )
        val p = FeedPager(this, "watch later", { c -> pages.getValue(c) })
        p.start(); yield(); yield()
        assertTrue(p.remove("a"))
        assertFalse(p.remove("zz"))
        assertEquals(listOf("b"), p.state.value.items.map(FeedItem::id))
        p.loadMore(); yield(); yield()
        assertEquals(listOf("b", "c"), p.state.value.items.map(FeedItem::id))
    }

    /** Issue #21: "Don't recommend channel" takes all of that channel's videos off the page. */
    @Test fun removeAllTakesEveryMatchAndKeepsThemSeen() = runBlocking {
        fun cv(id: String, ch: String) = VideoItem(id, "t$id", ch, null, null, null, null)
        val pages = mapOf<String?, FeedPage>(
            null to FeedPage(listOf(cv("a", "X"), cv("b", "Y"), cv("c", "X")), "c1"),
            "c1" to FeedPage(listOf(cv("a", "X"), cv("d", "Y")), null),
        )
        val p = FeedPager(this, "home", { c -> pages.getValue(c) })
        p.start(); yield(); yield()
        assertEquals(2, p.removeAll { (it as VideoItem).channel == "X" })
        assertEquals(0, p.removeAll { (it as VideoItem).channel == "X" })
        assertEquals(listOf("b"), p.state.value.items.map(FeedItem::id))
        p.loadMore(); yield(); yield()
        assertEquals(listOf("b", "d"), p.state.value.items.map(FeedItem::id))
    }

    @Test fun oneRequestAtATime() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val p = FeedPager(this, "home", { calls++; gate.await(); FeedPage(listOf(v("a")), "next") })
        p.start(); yield()
        p.start(); p.loadMore(); yield()
        assertEquals(1, calls)
        assertTrue(p.state.value.loading)
        gate.complete(Unit); yield(); yield()
        assertFalse(p.state.value.loading)
        assertEquals(1, calls)
    }

    @Test fun anErrorStopsPagingUntilRetry() = runBlocking {
        var fail = true
        var calls = 0
        val p = FeedPager(this, "home", { calls++; if (fail) throw java.io.IOException("offline") else FeedPage(listOf(v("a")), null) })
        p.start(); yield(); yield()
        assertEquals("offline", p.state.value.error)
        p.loadMore(); p.start(); yield()
        assertEquals("no request until asked", 1, calls)
        fail = false
        p.retry(); yield(); yield()
        assertNull(p.state.value.error)
        assertEquals(1, p.state.value.items.size)
        assertEquals(2, calls)
    }

    @Test fun keepFiltersItems() = runBlocking {
        val p = FeedPager(this, "home", { FeedPage(listOf(v("a"), PlaylistItem("PL1", "p", null, null, null)), null) },
            keep = { it is VideoItem })
        p.start(); yield(); yield()
        assertEquals(listOf("a"), p.state.value.items.map(FeedItem::id))
    }
}
