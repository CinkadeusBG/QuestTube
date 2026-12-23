package com.questtube.youtube.auth

/** Sign-in, token refresh and sign-out. Holds no UI: callers show the code. */
class YouTubeAuth(
    private val store: TokenStore,
    private val oauth: OAuthClient = OAuthClient(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = Thread::sleep,
    /** Swaps a refresh token for a new access token. The network by default; a fake in tests. */
    private val refresh: (String) -> TokenGrant = oauth::refresh,
) {
    /**
     * One refresh at a time (issue #42). A video's start sends several requests at once; when the token was
     * about to expire, each refreshed it and saved the file at the same moment, and two saves racing could
     * delete it, which signed the app out halfway through a video. Now the first refreshes and the rest wait,
     * then find the new token already stored.
     */
    private val lock = Any()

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
        throw CodeExpiredException()
    }

    /** A valid access token, refreshed when it has under a minute left. Throws if signed out or refresh is refused. */
    fun accessToken(forceRefresh: Boolean = false): String {
        // Most calls find a good token and never wait on the lock.
        if (!forceRefresh) store.load()?.takeIf { it.expiresAtMs - clock() > 60_000 }?.let { return it.accessToken }
        synchronized(lock) {
            val t = store.load() ?: throw AuthException("not signed in")
            // Read again inside the lock: another caller may have refreshed while this one waited.
            if (!forceRefresh && t.expiresAtMs - clock() > 60_000) return t.accessToken
            return refreshed(t)
        }
    }

    private fun refreshed(t: StoredTokens): String {
        val g = refresh(t.refreshToken)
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

    /**
     * Revokes the grant with Google, then deletes the tokens (`03-architecture.md` 4.3). The tokens are
     * deleted even if the revoke fails, so the device is signed out either way. Returns the revoke's
     * HTTP code, or null when nothing was stored or the request could not be sent.
     */
    fun signOut(revoke: Boolean = true): Int? {
        val t = store.load()
        val code = if (revoke && t != null) runCatching { oauth.revoke(t.refreshToken) }.getOrNull() else null
        store.clear()
        return code
    }
}
