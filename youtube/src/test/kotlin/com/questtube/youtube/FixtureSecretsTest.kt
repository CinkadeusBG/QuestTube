package com.questtube.youtube

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FixtureSecretsTest {
    @Test
    fun committedFixturesHoldNoSecrets() {
        val files = fixtureDir().walkTopDown().filter { it.isFile }.toList()
        assertTrue("expected at least one committed fixture", files.isNotEmpty())
        val hits = files.flatMap { file ->
            FixtureSecrets.findSecrets(file.readText()).map { finding ->
                "${file.name}:${finding.line} ${finding.kind}"
            }
        }
        assertTrue(hits.joinToString(), hits.isEmpty())
    }

    @Test
    fun detectorCatchesAnEmailAndAnAccessToken() {
        val email = "person" + "@" + "example.com"
        val access = "ya" + "29." + "abcdefghij"
        assertEquals("email", FixtureSecrets.findSecrets(email).single().kind)
        assertEquals("oauth-access", FixtureSecrets.findSecrets(access).single().kind)
    }

    @Test
    fun detectorCatchesANamedSecretAndAllowsAPlaceholder() {
        val live = """{"access_token":"abcdefghijklmnop"}"""
        val placeholder = """{"access_token":"REDACTED"}"""
        assertEquals("access_token", FixtureSecrets.findSecrets(live).single().kind)
        assertTrue(FixtureSecrets.findSecrets(placeholder).isEmpty())
    }

    @Test
    fun ordinaryFixtureTextIsClean() {
        val text = """{"videoId":"abcdefghijk","title":"Example","channel":"Example channel"}"""
        assertTrue(FixtureSecrets.findSecrets(text).isEmpty())
    }

    private fun fixtureDir(): File {
        val url = checkNotNull(javaClass.classLoader.getResource("fixtures")) {
            "fixtures resource missing"
        }
        return File(url.toURI())
    }
}
