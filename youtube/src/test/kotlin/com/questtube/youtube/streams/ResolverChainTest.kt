package com.questtube.youtube.streams

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class ResolverChainTest {
    private var now = 1_000_000L

    /** A resolver that answers from [outcomes], one per call, and counts its calls. */
    private class Fake(override val name: String, vararg outcomes: StreamFailure?) : StreamResolver {
        private val queue = ArrayDeque(outcomes.toList())
        var calls = 0
        override suspend fun resolve(videoId: String): ResolvedStreams {
            calls++
            val f = queue.removeFirstOrNull()
            if (f != null) throw StreamException(f, "$name fails")
            return ResolvedStreams(videoId, name, 10, false, emptyList())
        }
    }

    private fun chain(vararg r: StreamResolver) = ResolverChain(r.toList(), clock = { now })

    @Test fun firstResolverWinsAndIsRemembered() { runBlocking {
        val a = Fake("a"); val b = Fake("b")
        val c = chain(a, b)
        assertEquals("a", c.resolve("v").resolver)
        assertEquals("a", c.lastUsed)
        assertEquals(0, b.calls)
    } }

    @Test fun anErrorThenASuccessElsewhereMovesTheBrokenOneBack() { runBlocking {
        val a = Fake("a", StreamFailure.ERROR); val b = Fake("b")
        val c = chain(a, b)
        assertEquals("b", c.resolve("v1").resolver)
        assertEquals(listOf("b", "a"), c.health().map { it.name })
        assertNotNull(c.health().last().demotedUntilMs)
        // Next video starts with b; a is not asked.
        assertEquals("b", c.resolve("v2").resolver)
        assertEquals(1, a.calls)
        // Ten minutes on, your order is back.
        now += 10 * 60_000L + 1
        assertEquals(listOf("a", "b"), c.health().map { it.name })
        assertEquals("a", c.resolve("v3").resolver)
    } }

    @Test fun everyResolverFailingDemotesNobody() { runBlocking {
        val a = Fake("a", StreamFailure.ERROR); val b = Fake("b", StreamFailure.ERROR)
        val c = chain(a, b)
        try { c.resolve("v"); fail("expected a failure") } catch (_: StreamException) {}
        assertEquals(listOf("a", "b"), c.health().map { it.name })
        assertNull(c.health().first().demotedUntilMs)
        assertNotNull(c.health().first().lastFailure)
    } }

    @Test fun anUnplayableVideoDemotesNobody() { runBlocking {
        val a = Fake("a", StreamFailure.UNPLAYABLE); val b = Fake("b")
        val c = chain(a, b)
        assertEquals("b", c.resolve("v").resolver)
        assertEquals(listOf("a", "b"), c.health().map { it.name })
    } }

    @Test fun aBotCheckPausesThatResolver() { runBlocking {
        val a = Fake("a", StreamFailure.BOT_CHECK); val b = Fake("b")
        val c = chain(a, b)
        assertEquals("b", c.resolve("v1").resolver)
        assertNotNull(c.health().first { it.name == "a" }.pausedUntilMs)
        assertEquals("b", c.resolve("v2").resolver)
        assertEquals(1, a.calls)
    } }
}
