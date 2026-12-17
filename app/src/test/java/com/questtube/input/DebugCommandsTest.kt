package com.questtube.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DebugCommandsTest {
    @Test
    fun pingHasALogLine() {
        assertEquals("ping ok", DebugCommands.logLineFor("ping"))
        assertEquals("ping ok", DebugCommands.logLineFor("  ping  "))
    }

    @Test
    fun blankCommandIsIgnored() {
        assertNull(DebugCommands.logLineFor(null))
        assertNull(DebugCommands.logLineFor("  "))
    }

    @Test
    fun unknownCommandDoesNotEchoTheText() {
        assertEquals("unknown command", DebugCommands.logLineFor("not-a-command"))
    }
}
