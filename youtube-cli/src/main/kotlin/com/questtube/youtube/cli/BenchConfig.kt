package com.questtube.youtube.cli

import com.questtube.youtube.auth.FileTokenStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/** Local bench config in `.questtube/config.json` under the home folder, outside the repo. */
data class BenchConfig(val testAccount: String?) {
    companion object {
        val file: File get() = FileTokenStore.defaultDir().resolve("config.json")

        fun load(): BenchConfig {
            if (!file.isFile) return BenchConfig(null)
            val handle = runCatching {
                Json.parseToJsonElement(file.readText()).jsonObject["testAccount"]?.jsonPrimitive?.content
            }.getOrNull()
            return BenchConfig(handle?.let { if (it.startsWith("@")) it else "@$it" })
        }
    }
}
