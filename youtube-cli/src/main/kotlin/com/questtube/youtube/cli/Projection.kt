package com.questtube.youtube.cli

import com.questtube.youtube.history.TvPlayer
import com.questtube.youtube.history.TvPlayerScript
import com.questtube.youtube.innertube.InnerTubeException
import kotlinx.coroutines.runBlocking

/**
 * `projection VIDEO_ID...` (P8-1): how each video is meant to be seen, from the signed-in TV `player`
 * call the app makes before playback. One request per video, 2 s apart. Read-only.
 */
internal fun projectionCommand(args: List<String>): Int {
    val ids = args.filter { !it.startsWith("--") }
    if (ids.isEmpty()) { System.err.println("projection needs a video ID"); return 2 }
    val it = innerTube()
    val player = TvPlayer(it, TvPlayerScript(it))
    var failed = 0
    for ((i, id) in ids.withIndex()) {
        if (i > 0) Thread.sleep(2000)
        try {
            val info = runBlocking { player.fetch(id) }
            println("$id | ${info.projection} | tracking URLs ${if (info.tracking != null) "present" else "none"}")
        } catch (e: InnerTubeException) {
            println("$id | FAILED ${e.message}"); failed++
        }
    }
    return if (failed == 0) 0 else 1
}
