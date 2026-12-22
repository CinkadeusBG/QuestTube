package com.questtube.youtube.cli

import com.questtube.youtube.auth.AccountInfoClient
import com.questtube.youtube.auth.AuthException
import com.questtube.youtube.auth.FileTokenStore
import com.questtube.youtube.auth.YouTubeAuth
import com.questtube.youtube.innertube.FileVisitorStore
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.innertube.InnerTubeException
import java.io.File
import kotlin.system.exitProcess

/**
 * PC test bench for the :youtube module, and (under `dlna`) the :dlna module.
 * The command text is never echoed: a mistyped argument must not land in a log.
 * Nothing here prints a token.
 */
fun main(args: Array<String>) {
    // Titles hold any script and emoji. Print UTF-8, not the Windows code page.
    System.setOut(java.io.PrintStream(java.io.FileOutputStream(java.io.FileDescriptor.out), true, "UTF-8"))
    val cmd = args.firstOrNull()
    if (cmd == null || cmd == "help" || cmd == "--help") {
        println("questtube bench commands:")
        println("  signin [--capture] [--force-refresh] [--sign-out]")
        println("  browse [--profile tv|android_vr|web|all] [--id BROWSE_ID] [--capture]")
        println("  raw ENDPOINT [key=value ...] [--profile P]   (read-only endpoints, saves to captures/)")
        println("  home | subs | history | watchlater | liked | playlists [--pages N] [--capture]")
        println("  playlist ID [--pages N] [--capture]")
        println("  shorts [--pages N]      the account's Shorts sequence (read-only; page 1 is two requests)")
        println("  watch VIDEO_ID          details and related videos")
        println("  comments VIDEO_ID [--pages N]")
        println("  channel CHANNEL_ID [--more]")
        println("  search QUERY [--pages N] [--sort relevance|popularity] [--format any|flat|vr180|sphere_360|three_d|live|uhd_4k|hdr]")
        println("               [--uploaded any|today|week|month|year] [--params RAW]   (--params: one request, hand-made filter)")
        println("  suggest QUERY")
        println("  resolve VIDEO_ID... [--resolver android_vr|newpipe|both] [--download] [--chunk-mb N] [--formats]")
        println("  tvplayer VIDEO_ID... [--solve-newpipe] [--download]   (P1-6 spike: signed-in TV player)")
        println("  projection VIDEO_ID...  flat, 360 or VR180, from the signed-in TV player (read-only)")
        println("  playlist-options VIDEO_ID   the account's playlists, and which hold the video (read-only)")
        println("  like | dislike | save VIDEO_ID, subscribe CHANNEL_ID   (round trip on the test account only, undone)")
        println("  playlist-add PLAYLIST_ID VIDEO_ID                      (round trip on the test account only, undone)")
        println("  feedback-menu [--capture]   which Home tiles offer Not interested / Don't recommend channel (read-only)")
        println("  not-interested | dont-recommend [VIDEO_ID] [--capture]  (test account only; CANNOT be undone)")
        println("  dlna scan [--host ADDRESS]                 media servers on the local network (nothing goes to YouTube)")
        println("  dlna browse SERVER [OBJECT_ID] [--start N] [--count N] [--capture]   SERVER: an address, or a description's http:// address")
        println("  dlna probe SERVER OBJECT_ID                one byte of each way the server offers a video: is it there, can it seek")
        return
    }
    val code = try {
        when (cmd) {
            "signin" -> signin(args.drop(1).toSet())
            "browse" -> browse(args.drop(1))
            "raw" -> raw(args.drop(1))
            "watch" -> watchCommand(args.drop(1))
            "comments" -> commentsCommand(args.drop(1))
            "channel" -> channelCommand(args.drop(1))
            "search" -> searchCommand(args.drop(1))
            "suggest" -> suggestCommand(args.drop(1))
            "resolve" -> resolveCommand(args.drop(1))
            "tvplayer" -> tvPlayerSpike(args.drop(1))
            "projection" -> projectionCommand(args.drop(1))
            "live" -> liveCommand(args.drop(1))
            "like", "dislike", "subscribe", "save", "playlist-add" -> writeCommand(cmd, args.drop(1))
            "playlist-options" -> playlistOptionsCommand(args.drop(1))
            "feedback-menu" -> feedbackMenuCommand(args.drop(1))
            "not-interested", "dont-recommend" -> feedbackWriteCommand(cmd, args.drop(1))
            "report-play" -> reportPlayCommand(args.drop(1))
            "doctor" -> doctorCommand(args.drop(1))
            "shorts" -> shortsCommand(args.drop(1))
            "dlna" -> dlnaCommand(args.drop(1))
            in FEED_COMMANDS.keys, "playlist" -> feedCommand(cmd, args.drop(1))
            else -> { System.err.println("unknown command"); 2 }
        }
    } catch (e: AuthException) {
        System.err.println("failed: ${e.message}")
        1
    } catch (e: InnerTubeException) {
        System.err.println("failed: ${e.message}")
        1
    } catch (e: com.questtube.dlna.DlnaException) {
        System.err.println("failed: ${e.message}")
        1
    }
    exitProcess(code)
}

private fun signin(flags: Set<String>): Int {
    val auth = YouTubeAuth(FileTokenStore())
    if ("--sign-out" in flags) {
        val code = auth.signOut()
        println("signed out: grant revoked ${code?.let { "(HTTP $it)" } ?: "(not sent)"}, token file deleted")
        return 0
    }
    val config = BenchConfig.load()
    if (!auth.isSignedIn()) {
        auth.signIn { d ->
            println("On your phone open ${d.verificationUrl} and enter code ${d.userCode}.")
            println("Choose the TEST account (${config.testAccount ?: "not named in config"}). Waiting for approval...")
        }
        println("approved")
    } else {
        println("already signed in, no code needed")
    }
    auth.accessToken(forceRefresh = "--force-refresh" in flags)
    if ("--force-refresh" in flags) println("forced refresh succeeded")

    val client = AccountInfoClient(innerTube(auth))
    if ("--capture" in flags) {
        capture("accounts_list.json", client.fetchRaw())
    }
    val info = client.fetch()
    auth.rememberHandle(info.handle)
    println("signed in as: ${info.name ?: "?"} ${info.handle ?: "(handle not found)"}")
    val named = config.testAccount
    when {
        named == null -> println("test account: NOT NAMED. Add testAccount to ${BenchConfig.file}")
        info.handle == null -> println("test account: UNKNOWN, could not read the handle")
        info.handle.equals(named, ignoreCase = true) -> println("this IS the test account ($named)")
        else -> println("this is NOT the test account (config names $named)")
    }
    return 0
}

/** The bench's one transport. Signed-in calls get a fresh token on demand. */
internal fun innerTube(auth: YouTubeAuth = YouTubeAuth(FileTokenStore())): InnerTube =
    InnerTube(
        http = benchHttp,
        accessToken = if (auth.isSignedIn()) ({ auth.accessToken() }) else null,
        visitor = FileVisitorStore(),
    )

/** Every InnerTube request the bench sends, counted, so a write command can show it sent nothing. */
internal var innerTubeRequests = 0
    private set
internal var innerTubeWrites = 0
    private set
private val WRITE_PATHS = listOf("/like/like", "/like/removelike", "/like/dislike", "/subscription/subscribe",
    "/subscription/unsubscribe", "/browse/edit_playlist", "/playlist/create", "/playlist/delete", "/api/stats/playback", "/api/stats/watchtime", "/feedback")

private val benchHttp: okhttp3.OkHttpClient = okhttp3.OkHttpClient.Builder()
    .addInterceptor { chain ->
        innerTubeRequests++
        val path = chain.request().url.encodedPath
        if (WRITE_PATHS.any { path.endsWith(it) }) innerTubeWrites++
        chain.proceed(chain.request())
    }
    .build()

/** Writes a raw response under the git-ignored `captures/` folder. */
internal fun capture(name: String, raw: String) {
    val dir = File("captures").apply { mkdirs() }
    File(dir, name).writeText(raw)
    println("raw response saved to captures/$name (git-ignored)")
}
