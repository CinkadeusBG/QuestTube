package com.questtube.youtube.auth

import com.questtube.youtube.ClientProfiles
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.innertube.InnerTubeException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Who is signed in. Display fields only, safe to print. */
data class AccountInfo(val name: String?, val handle: String?)

object AccountInfoParser {
    /** Finds the first account entry anywhere in an `accounts_list` response. */
    fun parse(root: JsonElement): AccountInfo {
        var name: String? = null
        var handle: String? = null
        fun text(e: JsonElement?): String? = when (e) {
            is JsonPrimitive -> e.content
            is JsonObject -> (e["simpleText"] as? JsonPrimitive)?.content
                ?: (e["runs"] as? JsonArray)?.joinToString("") { ((it as? JsonObject)?.get("text") as? JsonPrimitive)?.content.orEmpty() }
            else -> null
        }
        fun walk(e: JsonElement) {
            when (e) {
                is JsonObject -> {
                    if (name == null) text(e["accountName"])?.let { name = it }
                    if (handle == null) text(e["channelHandle"])?.let { handle = it }
                    e.values.forEach(::walk)
                }
                is JsonArray -> e.forEach(::walk)
                else -> {}
            }
        }
        walk(root)
        return AccountInfo(name, handle)
    }
}

/** Reads the signed-in account with the TV profile. Endpoint per YouTube.js AccountManager.getInfo, read 2026-12-17. */
class AccountInfoClient(private val innerTube: InnerTube) {
    fun fetch(): AccountInfo = AccountInfoParser.parse(Json.parseToJsonElement(fetchRaw()))

    fun fetchRaw(): String = try {
        innerTube.call(ClientProfiles.TV, "account/accounts_list").raw
    } catch (e: InnerTubeException) {
        throw AuthException(e.message ?: "accounts_list failed")
    }
}
