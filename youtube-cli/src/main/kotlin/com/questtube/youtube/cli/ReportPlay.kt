package com.questtube.youtube.cli

import com.questtube.youtube.actions.TestAccountWriteGuard
import com.questtube.youtube.actions.WriteRefusedException
import com.questtube.youtube.auth.AccountInfoClient
import com.questtube.youtube.auth.FileTokenStore
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.youtube.feeds.Feed
import com.questtube.youtube.feeds.TvYouTubeFeeds
import com.questtube.youtube.feeds.VideoItem
import com.questtube.youtube.history.TvHistoryReporter
import com.questtube.youtube.history.TvPlayerScript
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/**
 * `report-play VIDEO_ID` (P1-9): a simulated 30-second play on the test account, then a history read.
 *
 * Reports the start, then the watched span at 10, 20 and 30 s of wall time, as the TV player response's
 * `videostatsScheduledFlushWalltimeSeconds` asks. The history entry is the one test write that is not
 * undone, and the guard keeps it on the test account.
 */
internal fun reportPlayCommand(args: List<String>): Int = runBlocking {
    val id = args.firstOrNull { !it.startsWith("--") && it.length == 11 }
        ?: run { System.err.println("report-play needs an 11-character video ID"); return@runBlocking 2 }
    val code = reportPlay(id)
    println("-- InnerTube requests sent: $innerTubeRequests, of them writes: $innerTubeWrites")
    code
}

internal suspend fun reportPlay(id: String): Int {
    val auth = YouTubeAuth(FileTokenStore())
    val it = innerTube(auth)
    val guard = TestAccountWriteGuard(BenchConfig.load().testAccount, auth::isSignedIn) { AccountInfoClient(it).fetch() }
    try { guard.check() } catch (e: WriteRefusedException) { println("report-play $id | REFUSED: ${e.message}"); return 1 }

    val feeds = TvYouTubeFeeds(it, cacheMs = 0)
    suspend fun firstInHistory() = (feeds.feed(Feed.HISTORY).items.firstOrNull() as? VideoItem)?.id
    if (firstInHistory() == id) {
        println("report-play $id | already first in history; pick another video so the check means something")
        return 1
    }
    println("report-play $id | before: not first in history")
    delay(1500)
    val report = TvHistoryReporter(it, TvPlayerScript(it), guard).start(id)
        ?: run { println("report-play $id | FAIL: no tracking URLs in the TV player response"); return 1 }
    println("report-play $id | playback reported at 0 s")
    var last = 0.0
    for (t in listOf(10.0, 20.0, 30.0)) {
        delay(10_000)
        report.watched(last, t)
        last = t
    }
    println("report-play $id | watch time reported to 30 s")
    delay(3000)
    var first = firstInHistory()
    if (first != id) { delay(10_000); first = firstInHistory() }
    val ok = first == id
    println("report-play $id | after: ${if (ok) "first in history OK" else "NOT first in history FAIL"}")
    return if (ok) 0 else 1
}
