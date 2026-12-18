package com.questtube.youtube.auth

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Credentials for one signed-in account. Never print or log any field except [accountHandle]. */
@Serializable
data class StoredTokens(
    val refreshToken: String,
    val accessToken: String,
    /** Epoch millis at which [accessToken] stops being valid. */
    val expiresAtMs: Long,
    val accountHandle: String? = null,
) {
    override fun toString() = "StoredTokens(redacted)"

    /** JSON for a store to keep. Encrypting it is the store's job. */
    fun encode(): String = codec.encodeToString(serializer(), this)

    companion object {
        private val codec = Json { ignoreUnknownKeys = true }
        fun decode(text: String): StoredTokens? = runCatching { codec.decodeFromString(serializer(), text) }.getOrNull()
    }
}

interface TokenStore {
    fun load(): StoredTokens?
    fun save(tokens: StoredTokens)
    fun clear()
}

/** Token file in a folder outside the repo, `.questtube/` under the home folder by default. */
class FileTokenStore(private val file: File = defaultDir().resolve("tokens.json")) : TokenStore {
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): StoredTokens? =
        if (file.isFile) runCatching { json.decodeFromString<StoredTokens>(file.readText()) }.getOrNull() else null

    override fun save(tokens: StoredTokens) {
        file.parentFile.mkdirs()
        file.writeText(json.encodeToString(StoredTokens.serializer(), tokens))
        // Best effort: owner-only on POSIX. Windows keeps the user-profile ACL.
        runCatching {
            file.setReadable(false, false); file.setReadable(true, true)
            file.setWritable(false, false); file.setWritable(true, true)
        }
    }

    override fun clear() {
        file.delete()
    }

    companion object {
        fun defaultDir(): File = File(System.getProperty("user.home"), ".questtube")
    }
}
