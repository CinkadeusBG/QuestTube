package com.questtube.input

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.questtube.QuestLog

/** Debug builds only. Send `ping` with an explicit broadcast. See SETUP.md. */
class DebugCommandReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DebugCommands.ACTION) return
        val line = DebugCommands.logLineFor(intent.getStringExtra(DebugCommands.EXTRA_COMMAND))
            ?: return
        Log.i(QuestLog.tag("Debug"), line)
    }
}
