package com.questtube.playback

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Issue #52: videos the owner asked to play in mono. One key a line in [file], loaded once. The key is
 * the YouTube id, or the made-up `lan:` key of a file from a media server. Titles are never stored.
 *
 * Turning Mono off removes the key, so the file lists only videos that are mono now. A missing or
 * unreadable file is an empty list. A save writes a temporary file and renames it over the old one,
 * and never deletes the old file when the save fails (issue #42).
 */
class MonoVideos(private val file: File) {
    private val keys = LinkedHashSet<String>()

    init {
        load()
    }

    val size: Int get() = keys.size

    fun contains(key: String): Boolean = key in keys

    /**
     * Adds [key] when [on], removes it when off. Caps at [MAX] keys, dropping the oldest. Returns
     * whether the set changed.
     */
    fun set(key: String, on: Boolean): Boolean {
        if (!usable(key)) return false
        val changed = if (on) {
            val added = keys.add(key)
            if (added) trim()
            added
        } else keys.remove(key)
        if (changed) save()
        return changed
    }

    private fun load() {
        keys.clear()
        if (!file.isFile) return
        val lines = runCatching { file.readLines() }.getOrNull() ?: return
        for (line in lines) {
            val key = line.trim()
            if (usable(key)) keys.add(key)
        }
        trim()
    }

    private fun trim() {
        while (keys.size > MAX) {
            val oldest = keys.iterator().next()
            keys.remove(oldest)
        }
    }

    private fun save() {
        val parent = file.parentFile ?: return
        if (!parent.exists() && !parent.mkdirs()) return
        val tmp = runCatching { File.createTempFile(file.name, ".tmp", parent) }.getOrNull() ?: return
        try {
            tmp.writeText(keys.joinToString("\n", postfix = if (keys.isEmpty()) "" else "\n"))
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            // The old file stays. A failed save must not wipe the list (issue #42).
        } finally {
            tmp.delete()
        }
    }

    companion object {
        const val MAX = 2_000
        /** Long enough for a YouTube id (11) and a `lan:` key (20); anything longer is rubbish. */
        const val MAX_KEY = 64

        fun usable(key: String): Boolean = key.isNotEmpty() && key.length <= MAX_KEY && key.none { it.isWhitespace() }
    }
}
