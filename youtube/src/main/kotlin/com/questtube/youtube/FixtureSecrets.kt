package com.questtube.youtube

/**
 * Rejects committed InnerTube fixtures that still hold account data.
 *
 * A finding names the kind and the line. It never includes the matched text,
 * so a test failure cannot print a token.
 */
object FixtureSecrets {
    data class Finding(val kind: String, val line: Int)

    private val email =
        Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9][A-Za-z0-9.\-]*\.[A-Za-z]{2,}""")
    private val oauthAccess = Regex("""ya29\.[0-9A-Za-z\-_]{8,}""")
    private val oauthRefresh = Regex("""1//[0-9A-Za-z\-_]{8,}""")
    private val jwt =
        Regex("""eyJ[A-Za-z0-9_\-]{8,}\.[A-Za-z0-9_\-]{8,}\.[A-Za-z0-9_\-]+""")
    private val bearer = Regex("""Bearer\s+[A-Za-z0-9\-._~+/]{16,}={0,2}""")
    private val namedSecret =
        Regex(
            """"(access_token|refresh_token|id_token|client_secret)"\s*:\s*"([^"]*)"""",
            RegexOption.IGNORE_CASE,
        )
    private val placeholders = setOf("", "redacted", "<redacted>")

    fun findSecrets(text: String): List<Finding> {
        val findings = mutableListOf<Finding>()
        text.lines().forEachIndexed { index, line ->
            val lineNumber = index + 1
            if (email.containsMatchIn(line)) findings += Finding("email", lineNumber)
            if (oauthAccess.containsMatchIn(line)) findings += Finding("oauth-access", lineNumber)
            if (oauthRefresh.containsMatchIn(line)) findings += Finding("oauth-refresh", lineNumber)
            if (jwt.containsMatchIn(line)) findings += Finding("jwt", lineNumber)
            if (bearer.containsMatchIn(line)) findings += Finding("bearer", lineNumber)
            namedSecret.findAll(line).forEach { match ->
                val value = match.groupValues[2].trim()
                if (value.lowercase() !in placeholders) {
                    findings += Finding(match.groupValues[1].lowercase(), lineNumber)
                }
            }
        }
        return findings
    }
}
