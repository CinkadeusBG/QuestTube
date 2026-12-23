package com.questtube.auth

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.questtube.youtube.auth.StoredTokens
import com.questtube.youtube.auth.TokenStore
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The headset's token store (`03-architecture.md` 11): the tokens' JSON, encrypted with AES-GCM under a
 * key that lives in the Android Keystore and never leaves it. The file holds the 12-byte IV, then the
 * ciphertext. A file that cannot be decrypted (key lost after a restore, say) counts as signed out.
 */
class KeystoreTokenStore(private val file: File) : TokenStore {

    override fun load(): StoredTokens? = synchronized(LOCK) {
        if (!file.isFile) null
        else runCatching {
            val bytes = file.readBytes()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
            StoredTokens.decode(String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE), Charsets.UTF_8))
        }.getOrNull()
    }

    /**
     * Writes a new file beside the old one and swaps it in whole. Issue #42: this used to fall back to
     * deleting the old file when the swap failed, and two saves at once made the swap fail, so the account
     * was lost. The old file now stays until the new one replaces it, and saves take turns.
     */
    override fun save(tokens: StoredTokens): Unit = synchronized(LOCK) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        check(iv.size == IV_SIZE) { "unexpected IV size" }
        val sealed = cipher.doFinal(tokens.encode().toByteArray(Charsets.UTF_8))
        val tmp = File.createTempFile(file.name, ".tmp", file.parentFile)
        try {
            tmp.writeBytes(iv + sealed)
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            tmp.delete() // gone already after a move; only a failed write leaves it
        }
    }

    override fun clear(): Unit = synchronized(LOCK) {
        file.delete()
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "questtube-tokens"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        /** Every store's file reads and writes take turns: the shelf and the account in use share a folder. */
        val LOCK = Any()
    }
}
