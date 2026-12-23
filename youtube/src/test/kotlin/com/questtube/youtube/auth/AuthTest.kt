package com.questtube.youtube.auth

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

class AuthTest {
    @Test
    fun parsesNameAndHandleFromNestedRunsAndText() {
        val root = Json.parseToJsonElement(
            """{"a":[{"b":{"accountName":{"simpleText":"Test Person"},"channelHandle":{"runs":[{"text":"@Some"},{"text":"One"}]}}}]}"""
        )
        assertEquals(AccountInfo("Test Person", "@SomeOne"), AccountInfoParser.parse(root))
    }

    @Test
    fun missingFieldsGiveNulls() {
        assertEquals(AccountInfo(null, null), AccountInfoParser.parse(Json.parseToJsonElement("""{"x":1}""")))
    }

    @Test
    fun tokenStoreRoundTripsAndClears() {
        val f = Files.createTempDirectory("qt").resolve("t.json").toFile()
        val s = FileTokenStore(f)
        assertNull(s.load())
        s.save(StoredTokens("r", "a", 5L, "@x"))
        assertEquals(StoredTokens("r", "a", 5L, "@x"), s.load())
        s.clear()
        assertNull(s.load())
    }

    @Test
    fun tokensEncodeAndDecode() {
        val t = StoredTokens("r", "a", 5L, "@x")
        assertEquals(t, StoredTokens.decode(t.encode()))
        assertNull(StoredTokens.decode("not json"))
    }

    @Test
    fun signOutWithNothingStoredSendsNothing() {
        val f = Files.createTempDirectory("qt").resolve("t.json").toFile()
        // An OAuthClient that would fail if used: no request is made when nothing is stored.
        assertNull(YouTubeAuth(FileTokenStore(f)).signOut())
    }

    @Test
    fun manyCallersAtOnceRefreshAnExpiringTokenOnce() {
        // Issue #42: a video's first requests all found the token expiring and refreshed it together.
        val f = Files.createTempDirectory("qt").resolve("t.json").toFile()
        val store = FileTokenStore(f).apply { save(StoredTokens("r", "old", expiresAtMs = 1_000L)) }
        val refreshes = java.util.concurrent.atomic.AtomicInteger()
        val auth = YouTubeAuth(store, clock = { 0L }, refresh = { _ ->
            refreshes.incrementAndGet()
            Thread.sleep(50) // long enough for every caller to arrive while it runs
            TokenGrant("new", null, 3600)
        })
        val start = java.util.concurrent.CountDownLatch(1)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(8)
        val answers = (1..8).map { pool.submit<String> { start.await(); auth.accessToken() } }
        start.countDown()
        val tokens = answers.map { it.get() }
        pool.shutdown()
        assertEquals(1, refreshes.get())
        assertEquals(List(8) { "new" }, tokens)
        assertEquals("r", store.load()?.refreshToken)
    }

    @Test
    fun aGoodTokenIsNotRefreshed() {
        val f = Files.createTempDirectory("qt").resolve("t.json").toFile()
        val store = FileTokenStore(f).apply { save(StoredTokens("r", "a", expiresAtMs = 10 * 60_000L)) }
        val auth = YouTubeAuth(store, clock = { 0L }, refresh = { error("no refresh expected") })
        assertEquals("a", auth.accessToken())
    }

    @Test
    fun tokensNeverAppearInToString() {
        assertFalse(StoredTokens("secretR", "secretA", 1).toString().contains("secret"))
    }
}
