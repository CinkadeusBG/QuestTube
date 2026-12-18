package com.questtube.playback

import android.os.SystemClock
import java.io.File

/**
 * R29 investigation: the last [capacity] media requests of the current session, written to [file] when the
 * session ends or fails. Each line holds the time since the session started, the event, itag, byte
 * range, the media time the chunk starts at, bytes and duration. Never the URL: it carries the IP
 * address and signatures.
 */
class MediaTrace(private val file: File?, private val capacity: Int = 400) {
    private val lines = ArrayDeque<String>()
    private var startedAt = SystemClock.uptimeMillis()

    fun reset() {
        lines.clear()
        startedAt = SystemClock.uptimeMillis()
    }

    fun add(line: String) {
        if (lines.size == capacity) lines.removeFirst()
        lines.addLast("+${"%.1f".format((SystemClock.uptimeMillis() - startedAt) / 1000.0)}s $line")
    }

    fun write(header: String) {
        val f = file ?: return
        runCatching { f.writeText(header + "\n" + lines.joinToString("\n") + "\n") }
    }
}
