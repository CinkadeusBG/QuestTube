package com.questtube

/** One log tag per subsystem, always under `QuestTube/`. */
object QuestLog {
    fun tag(subsystem: String): String = "QuestTube/$subsystem"
}
