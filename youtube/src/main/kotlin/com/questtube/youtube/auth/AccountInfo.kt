package com.questtube.youtube.auth

import com.questtube.youtube.ClientProfiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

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
class AccountInfoClient(private val http: OkHttpClient = OkHttpClient()) {
    fun fetch(accessToken: String): AccountInfo = parse(fetchRaw(accessToken))

    fun fetchRaw(accessToken: String): String {
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", ClientProfiles.TV.name)
                    put("clientVersion", ClientProfiles.TV.version)
                    put("userAgent", ClientProfiles.TV.userAgent)
                    put("hl", "en")
                    put("gl", "US")
                }
            }
        }
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/account/accounts_list?prettyPrint=false&alt=json")
            .header("Authorization", "Bearer $accessToken")
            .header("User-Agent", ClientProfiles.TV.userAgent)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(req).execute().use {
            if (!it.isSuccessful) throw AuthException("accounts_list failed with HTTP ${it.code}")
            return it.body!!.string()
        }
    }

    private fun parse(raw: String) = AccountInfoParser.parse(Json.parseToJsonElement(raw))
}
