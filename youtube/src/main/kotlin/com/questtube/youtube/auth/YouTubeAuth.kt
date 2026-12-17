package com.questtube.youtube.auth

/** Sign-in, token refresh and sign-out. Holds no UI: callers show the code. */
class YouTubeAuth(
    private val store: TokenStore,
    private val oauth: OAuthClient = OAuthClient(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = Thread::sleep,
) {
    fun isSignedIn() = store.load() != null

    fun storedHandle(): String? = store.load()?.accountHandle

    /** Asks for a code, calls [showCode], then polls until approved. Stores the tokens. */
    fun signIn(showCode: (DeviceCode) -> Unit): StoredTokens {
        val device = oauth.requestDeviceCode()
        showCode(device)
        var interval = device.intervalSeconds
        val deadline = clock() + device.expiresInSeconds * 1000L
        while (clock() < deadline) {
            sleep(interval * 1000L)
            val grant = oauth.pollOnce(device) { interval += 5 }
            if (grant != null) {
                val tokens = StoredTokens(
                    refreshToken = grant.refreshToken ?: throw AuthException("approval returned no refresh token"),
                    accessToken = grant.accessToken,
                    expiresAtMs = clock() + grant.expiresInSeconds * 1000L,
                )
                store.save(tokens)
                return tokens
            }
        }
        throw AuthException("the code expired before it was approved")
    }

    /** A valid access token, refreshed when it has under a minute left. Throws if signed out or refresh is refused. */
    fun accessToken(forceRefresh: Boolean = false): String {
        val t = store.load() ?: throw AuthException("not signed in")
        if (!forceRefresh && t.expiresAtMs - clock() > 60_000) return t.accessToken
        val g = oauth.refresh(t.refreshToken)
        val updated = t.copy(
            accessToken = g.accessToken,
            refreshToken = g.refreshToken ?: t.refreshToken,
            expiresAtMs = clock() + g.expiresInSeconds * 1000L,
        )
        store.save(updated)
        return updated.accessToken
    }

    fun rememberHandle(handle: String?) {
        store.load()?.let { store.save(it.copy(accountHandle = handle)) }
    }

    fun signOut() = store.clear()
}
