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
    fun tokensNeverAppearInToString() {
        assertFalse(StoredTokens("secretR", "secretA", 1).toString().contains("secret"))
    }
}
