package com.questtube.auth

import com.questtube.youtube.auth.TokenStore
import java.io.File

/**
 * The signed-in accounts that are not in use (P7-0, account switching, your request of 18 Dec 2026).
 * The account in use stays in the one [active] store that [com.questtube.youtube.auth.YouTubeAuth] reads,
 * so sign-in and token refresh are unchanged. Each other account is its own file in [dir], encrypted the
 * same way ([storeFor]). Switching swaps files; nothing is sent to Google.
 */
class AccountShelf(
    private val dir: File,
    private val active: TokenStore,
    private val storeFor: (File) -> TokenStore,
) {
    /** A saved account: [id] names its file, [handle] is how it shows. */
    data class Saved(val id: String, val handle: String?)

    /** The saved accounts, oldest first. A file that cannot be read is left out. */
    fun saved(): List<Saved> =
        files().mapNotNull { f -> storeFor(f).load()?.let { Saved(f.nameWithoutExtension, it.accountHandle) } }

    /** Puts the account in use on the shelf and leaves no account in use. False when none was in use. */
    fun shelveActive(): Boolean {
        val tokens = active.load() ?: return false
        dir.mkdirs()
        var f = File(dir, "${System.currentTimeMillis()}.bin")
        while (f.exists()) f = File(dir, "${f.nameWithoutExtension.toLong() + 1}.bin")
        storeFor(f).save(tokens)
        active.clear()
        return true
    }

    /** Makes the saved account [id] the one in use; the one in use before goes on the shelf. */
    fun activate(id: String): Boolean {
        val file = File(dir, "$id.bin")
        val tokens = storeFor(file).load() ?: return false
        shelveActive()
        active.save(tokens)
        file.delete()
        return true
    }

    /** After a sign-in: the same account saved before is dropped, so it never shows twice. */
    fun dropCopiesOfActive() {
        val handle = active.load()?.accountHandle ?: return
        files().filter { storeFor(it).load()?.accountHandle.equals(handle, ignoreCase = true) }.forEach { it.delete() }
    }

    private fun files(): List<File> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(".bin") }?.sortedBy { it.name }.orEmpty()
}
