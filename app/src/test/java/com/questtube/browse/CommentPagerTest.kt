package com.questtube.browse

import com.questtube.youtube.watch.Comment
import com.questtube.youtube.watch.CommentPage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentPagerTest {
    private fun c(id: String) = Comment(id, "a$id", "text $id", null, null, 0)

    @Test fun startsFromTheFirstPageTokenAndPagesToTheEnd() = runBlocking {
        val calls = mutableListOf<String>()
        val pages = mapOf("first" to CommentPage(listOf(c("1"), c("2")), "p2"), "p2" to CommentPage(listOf(c("2"), c("3")), null))
        val p = CommentPager(this, "first", { t -> calls += t; pages.getValue(t) })
        p.start(); yield(); yield()
        p.loadMore(); yield(); yield()
        p.loadMore(); yield()
        assertEquals(listOf("first", "p2"), calls)
        assertEquals(listOf("1", "2", "3"), p.state.value.comments.map { it.id })
        assertTrue(p.state.value.endReached)
    }

    @Test fun anErrorWaitsForRetry() = runBlocking {
        var fail = true
        var calls = 0
        val p = CommentPager(this, "first", { calls++; if (fail) throw java.io.IOException("offline") else CommentPage(listOf(c("1")), null) })
        p.start(); yield(); yield()
        assertEquals("offline", p.state.value.error)
        p.start(); p.loadMore(); yield()
        assertEquals(1, calls)
        fail = false
        p.retry(); yield(); yield()
        assertNull(p.state.value.error)
        assertEquals(1, p.state.value.comments.size)
    }
}
