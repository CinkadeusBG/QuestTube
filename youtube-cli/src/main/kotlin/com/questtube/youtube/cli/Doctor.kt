package com.questtube.youtube.cli

import com.questtube.youtube.auth.FileTokenStore
import com.questtube.youtube.diagnostics.Doctor
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.youtube.feeds.Feed
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.feeds.VideoItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/** Write targets. From `planning/test-videos.md`. */
private object DoctorTargets {
    const val VIDEO = Doctor.Targets.VIDEO
    const val CHANNEL = Doctor.Targets.CHANNEL
    /** `report-play` needs a video that is not already first in history; it takes whichever of these is not. */
    val HISTORY = listOf("9bZkp7q19f0", "xeXV1KoX034")
}

/**
 * `doctor [--writes]` (P1-10): every `:youtube` capability once, one line each, PASS or FAIL with the
 * failing part named. The read-only lines are the shared [Doctor], which the app's `doctor` debug command
 * also runs (P3-10): about 25 requests, one at a time with a pause between lines.
 * `--writes` adds the P1-8 round trips and the P1-9 history report on the test account, behind the same
 * guard as the single commands. Exits non-zero if any line fails.
 */
internal fun doctorCommand(args: List<String>): Int = runBlocking {
    val auth = YouTubeAuth(FileTokenStore())
    val it = innerTube(auth)
    val feeds = TvYouTubeFeeds(it, cacheMs = 0)
    var failed = Doctor(auth, it, BenchConfig.load().testAccount).run { line -> println(line) }

    if ("--writes" in args) {
        println("-- writes, on the test account only")
        for ((cmd, target) in listOf("like" to DoctorTargets.VIDEO, "subscribe" to DoctorTargets.CHANNEL, "save" to DoctorTargets.VIDEO)) {
            val code = roundTrip(cmd, target)
            println("%s  %-22s".format(if (code == 0) "PASS" else "FAIL", "$cmd round trip"))
            if (code != 0) failed++
            delay(1500)
        }
        val first = (feeds.feed(Feed.HISTORY).items.firstOrNull() as? VideoItem)?.id
        val target = DoctorTargets.HISTORY.first { v -> v != first }
        val code = reportPlay(target)
        println("%s  %-22s".format(if (code == 0) "PASS" else "FAIL", "history report"))
        if (code != 0) failed++
    }

    println("-- ${if (failed == 0) "all lines pass" else "$failed failed"}; InnerTube requests sent: $innerTubeRequests, of them writes: $innerTubeWrites")
    if (failed == 0) 0 else 1
}
