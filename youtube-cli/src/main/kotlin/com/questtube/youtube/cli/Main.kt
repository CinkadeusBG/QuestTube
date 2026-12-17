package com.questtube.youtube.cli

import com.questtube.youtube.auth.AccountInfoClient
import com.questtube.youtube.auth.AuthException
import com.questtube.youtube.auth.FileTokenStore
import com.questtube.youtube.auth.YouTubeAuth
import java.io.File
import kotlin.system.exitProcess

/**
 * PC test bench for the :youtube module.
 * The command text is never echoed: a mistyped argument must not land in a log.
 * Nothing here prints a token.
 */
fun main(args: Array<String>) {
    val cmd = args.firstOrNull()
    if (cmd == null || cmd == "help" || cmd == "--help") {
        println("questtube bench commands: signin [--capture] [--force-refresh] [--sign-out]")
        return
    }
    val code = try {
        when (cmd) {
            "signin" -> signin(args.drop(1).toSet())
            else -> { System.err.println("unknown command"); 2 }
        }
    } catch (e: AuthException) {
        System.err.println("failed: ${e.message}")
        1
    }
    exitProcess(code)
}

private fun signin(flags: Set<String>): Int {
    val auth = YouTubeAuth(FileTokenStore())
    if ("--sign-out" in flags) {
        auth.signOut()
        println("signed out, token file deleted")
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
    val token = auth.accessToken(forceRefresh = "--force-refresh" in flags)
    if ("--force-refresh" in flags) println("forced refresh succeeded")

    val client = AccountInfoClient()
    if ("--capture" in flags) {
        val dir = File("captures").apply { mkdirs() }
        File(dir, "accounts_list.json").writeText(client.fetchRaw(token))
        println("raw accounts_list saved to captures/accounts_list.json (git-ignored)")
    }
    val info = client.fetch(token)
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
