package com.questtube.auth

import android.util.Log
import com.questtube.QuestLog
import com.questtube.state.AppStore
import com.questtube.state.DeviceCode
import com.questtube.state.Intent
import com.questtube.youtube.auth.AccountInfoClient
import com.questtube.youtube.auth.AuthException
import com.questtube.youtube.auth.CodeExpiredException
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.youtube.innertube.InnerTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Sign-in, the launch-time account check and sign-out (`03-architecture.md` 4.3). Talks to the store
 * only through intents. Never logs a token or the user code.
 */
class AccountSession(
    private val auth: YouTubeAuth,
    private val innerTube: InnerTube,
    private val store: AppStore,
    private val scope: CoroutineScope,
) {
    private val tag = QuestLog.tag("Account")
    private var signIn: Job? = null

    /** At launch: a stored account goes straight to browsing; otherwise the sign-in screen asks for a code. */
    fun start() {
        scope.launch {
            if (withContext(Dispatchers.IO) { auth.isSignedIn() }) {
                Log.i(tag, "stored account ${auth.storedHandle() ?: "(handle unknown)"}")
                store.dispatch(Intent.CodeApproved)
                checkToken()
            } else {
                beginSignIn()
            }
        }
    }

    /** One refresh at launch. A refused refresh signs out; no network leaves the account signed in. */
    private suspend fun checkToken() {
        try {
            withContext(Dispatchers.IO) { auth.accessToken() }
        } catch (e: AuthException) {
            if (e.tokenRejected) {
                Log.w(tag, "stored token refused, back to sign-in")
                withContext(Dispatchers.IO) { auth.signOut(revoke = false) }
                store.dispatch(Intent.TokenRejected)
            } else Log.w(tag, "token check failed, staying signed in: ${e.message}")
        } catch (e: IOException) {
            Log.w(tag, "token check failed, staying signed in: ${e.javaClass.simpleName}")
        }
    }

    /** Asks for a code and waits for approval. A code that expires is replaced once; failures show on screen. */
    fun beginSignIn() {
        signIn?.cancel()
        signIn = scope.launch {
            try {
                runInterruptible(Dispatchers.IO) {
                    auth.signIn { device ->
                        scope.launch { store.dispatch(Intent.CodeIssued(DeviceCode(device.verificationUrl, device.userCode))) }
                        Log.i(tag, "code shown, waiting for approval (expires in ${device.expiresInSeconds} s)")
                    }
                }
                val handle = withContext(Dispatchers.IO) {
                    runCatching { AccountInfoClient(innerTube).fetch().handle }.getOrNull()?.also { auth.rememberHandle(it) }
                }
                Log.i(tag, "signed in as ${handle ?: "(handle unknown)"}")
                store.dispatch(Intent.CodeApproved)
            } catch (e: CodeExpiredException) {
                Log.i(tag, "code expired unused, asking for a new one")
                beginSignIn()
            } catch (e: AuthException) {
                Log.w(tag, "sign-in failed: ${e.message}")
                store.dispatch(Intent.SignInFailed("Sign-in failed. Try again."))
            } catch (e: IOException) {
                Log.w(tag, "sign-in failed: ${e.javaClass.simpleName}")
                store.dispatch(Intent.SignInFailed("No connection to Google. Try again."))
            }
        }
    }

    /** After the state went to SignedOut: revoke and delete on a real sign-out, then offer a new code. */
    fun afterSignOut(revoke: Boolean) {
        scope.launch {
            if (revoke) {
                val code = withContext(Dispatchers.IO) { auth.signOut() }
                Log.i(tag, "signed out: revoke ${code?.let { "HTTP $it" } ?: "not sent"}, tokens deleted")
            }
            beginSignIn()
        }
    }

    fun stop() {
        signIn?.cancel()
    }
}
