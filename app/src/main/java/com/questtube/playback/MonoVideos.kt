package com.questtube.playback

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Issue #52: the videos that play in mono. One key a line in [file], loaded once. Turning Mono off
 * removes the key, so the file only ever lists videos that are mono now. Pure Kotlin, tested on the PC.
 *
 * A missing or unreadable file is an empty list. Blank or over-long lines are skipped. The list is
 * capped at [CAP] keys, dropping the oldest. A save writes a temporary file and renames it over the
 * old one; a failed save never deletes the old file (issue #42).
 */
class MonoVideos(private val file: File) {
    private val keys = LinkedHashSet<String>()

    init {
        load()
    }

    val size: Int get() = keys.size

    fun contains(key: String): Boolean = key in keys

    /**
     * Adds [key] when [on] is true, removes it when false. Returns whether the list changed.
     * A save that fails leaves the in-memory list as it was after the change: the next successful
     * save writes it. The old file stays until a save replaces it.
     */
    fun set(key: String, on: Boolean): Boolean {
        if (key.isBlank() || key.length > MAX_KEY) return false
        val changed = if (on) {
            val added = keys.add(key)
            if (added) trim()
            added
        } else {
            keys.remove(key)
        }
        if (changed) save()
        return changed
    }

    private fun load() {
        keys.clear()
        if (!file.isFile) return
        val lines = runCatching { file.readLines() }.getOrElse { return }
        for (line in lines) {
            val key = line.trim()
            if (key.isEmpty() || key.length > MAX_KEY) continue
            keys.add(key)
        }
        trim()
    }

    private fun trim() {
        while (keys.size > CAP) {
            val oldest = keys.first()
            keys.remove(oldest)
        }
    }

    private fun save() {
        val parent = file.parentFile ?: return
        if (!parent.exists() && !parent.mkdirs()) return
        val tmp = runCatching { File.createTempFile(file.name, ".tmp", parent) }.getOrNull() ?: return
        try {
            tmp.writeText(if (keys.isEmpty()) "" else keys.joinToString("\n", postfix = "\n"))
            try {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (_: Exception) {
            // The old file stays. Issue #42 was a save that deleted its file.
        } finally {
            tmp.delete()
        }
    }

    companion object {
        const val FILE_NAME = "mono-videos.txt"
        const val CAP = 2_000
        /** Longer than a YouTube id (11) or a `lan:` key (20); a line past this is rubbish. */
        const val MAX_KEY = 64
    }
}
