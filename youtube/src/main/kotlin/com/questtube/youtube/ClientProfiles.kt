package com.questtube.youtube

/**
 * The only place client names, versions and user agents live.
 * Source: YouTube.js src/utils/Constants.ts, read 2026-12-17. Re-check when a call starts failing.
 */
data class ClientProfile(
    val name: String,
    val version: String,
    val userAgent: String,
)

object ClientProfiles {
    val TV = ClientProfile(
        name = "TVHTML5",
        version = "7.20260311.12.00",
        userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
    )
}
