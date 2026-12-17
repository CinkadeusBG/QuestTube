package com.questtube.youtube.cli

/**
 * PC test bench for the :youtube module. Subcommands arrive in Phase 1.
 * The command text is never echoed: a mistyped argument must not land in a log.
 */
fun main(args: Array<String>) {
    if (args.isEmpty() || args.first() == "help" || args.first() == "--help") {
        println("questtube bench: commands are added in Phase 1")
        return
    }
    System.err.println("unknown command")
    kotlin.system.exitProcess(2)
}
