package com.questtube.input

/**
 * Debug commands arrive as an explicit broadcast. Release builds have no receiver.
 * The raw command is never written to the log.
 */
object DebugCommands {
    const val ACTION = "com.questtube.DEBUG_COMMAND"
    const val EXTRA_COMMAND = "command"

    fun logLineFor(command: String?): String? {
        return when (command?.trim()) {
            "ping" -> "ping ok"
            null, "" -> null
            else -> "unknown command"
        }
    }
}
