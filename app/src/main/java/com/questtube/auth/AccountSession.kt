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
 * Sign-in, the launch-time account check, sign-out and switching between saved accounts
 * (`03-architecture.md` 4.3). Talks to the store only through intents. Never logs a token or the user code.
 */
class AccountSession(
    private val auth: YouTubeAuth,
    private val innerTube: InnerTube,
    private val store: AppStore,
    private val scope: CoroutineScope,
    private val shelf: AccountShelf,
    /** Told whenever the saved accounts may have changed, so Settings and the sign-in screen can list them. */
    private val onAccountsChanged: () -> Unit = {},
    /** Told on the main thread when another saved account comes in use, before the app goes to its Home page. */
    private val onSwitched: () -> Unit = {},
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
                withContext(Dispatchers.IO) { shelf.dropCopiesOfActive() }
                Log.i(tag, "signed in as ${handle ?: "(handle unknown)"}")
                onAccountsChanged()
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

    /** The saved accounts not in use, for Settings and the sign-in screen. Reads files: call off the main thread. */
    fun savedAccounts(): List<AccountShelf.Saved> = shelf.saved()

    /**
     * After the state went to SignedOut. [why] is the intent that did it:
     * - SignOut revokes and deletes the account in use; TokenRejected already deleted it. Either way a saved
     *   account takes over if there is one, otherwise the sign-in screen asks for a code.
     * - AddAccount keeps the account in use on the shelf and asks for a code.
     */
    fun afterSignOut(why: Intent) {
        scope.launch {
            when (why) {
                Intent.AddAccount -> {
                    val kept = withContext(Dispatchers.IO) { shelf.shelveActive() }
                    Log.i(tag, "adding an account: the one in use is ${if (kept) "kept" else "not there"}")
                    onAccountsChanged()
                    beginSignIn()
                    return@launch
                }
                Intent.SignOut -> {
                    val code = withContext(Dispatchers.IO) { auth.signOut() }
                    Log.i(tag, "signed out: revoke ${code?.let { "HTTP $it" } ?: "not sent"}, tokens deleted")
                }
                else -> {}
            }
            val next = withContext(Dispatchers.IO) { shelf.saved().firstOrNull() }
            if (next != null) switchTo(next.id) else { onAccountsChanged(); beginSignIn() }
        }
    }

    /** Makes the saved account [id] the one in use and starts again from its Home page. Nothing is sent to Google. */
    fun switchTo(id: String) {
        signIn?.cancel()
        scope.launch {
            val ok = withContext(Dispatchers.IO) { shelf.activate(id) }
            if (!ok) {
                Log.w(tag, "switch failed: saved account $id could not be read")
                onAccountsChanged()
                return@launch
            }
            Log.i(tag, "switched to ${withContext(Dispatchers.IO) { auth.storedHandle() } ?: "(handle unknown)"}")
            onAccountsChanged()
            // From Home to Home is no change of state, so the pages are dropped here rather than on the transition.
            onSwitched()
            store.dispatch(Intent.AccountSwitched)
            checkToken()
        }
    }

    fun stop() {
        signIn?.cancel()
    }
}
