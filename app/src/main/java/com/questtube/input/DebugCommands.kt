package com.questtube.input

/**
 * Debug commands arrive as an explicit broadcast. Release builds have no receiver.
 * The raw command is never written to the log.
 */
object DebugCommands {
    const val ACTION = "com.questtube.DEBUG_COMMAND"
    const val EXTRA_COMMAND = "command"

    /**
     * Commands the running app answers, such as `stats`. Set by the activity while it is alive. It
     * returns null for a command it does not know.
     */
    @Volatile
    var handler: ((String) -> String?)? = null

    fun logLineFor(command: String?): String? {
        return when (val c = command?.trim()) {
            "ping" -> "ping ok"
            null, "" -> null
            else -> handler?.invoke(c) ?: "unknown command"
        }
    }
}
