package com.questtube.youtube.auth

import com.questtube.youtube.ClientProfiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

/**
 * [tokenRejected] is true when Google refused the refresh token for good (`invalid_grant`: revoked,
 * expired or signed out elsewhere). The app then returns to the sign-in screen. Any other failure,
 * such as no network, leaves the account signed in.
 */
open class AuthException(message: String, val tokenRejected: Boolean = false) : Exception(message)

/** The device code ran out before anyone approved it. Ask for a new one. */
class CodeExpiredException : AuthException("the code expired before it was approved")

data class DeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUrl: String,
    val intervalSeconds: Int,
    val expiresInSeconds: Int,
)

data class TokenGrant(val accessToken: String, val refreshToken: String?, val expiresInSeconds: Int)

/**
 * Google's device-code flow with the YouTube TV app's client identity.
 * Flow and endpoints follow YouTube.js src/core/OAuth2.ts, read 2026-12-17.
 */
class OAuthClient(private val http: OkHttpClient = OkHttpClient()) {
    private val jsonType = "application/json".toMediaType()
    private val identity: ClientIdentity by lazy { fetchClientIdentity() }

    private data class ClientIdentity(val id: String, val secret: String)

    private fun fetchClientIdentity(): ClientIdentity {
        val page = get("$BASE/tv")
        val scriptPath = Regex("""<script\s+id="base-js"\s+src="([^"]+)"[^>]*></script>""").find(page)?.groupValues?.get(1)
            ?: throw AuthException("TV page has no base-js script; the sign-in client identity cannot be found")
        val script = get(if (scriptPath.startsWith("http")) scriptPath else BASE + scriptPath)
        val m = Regex("""clientId:"(?<id>[^"]+)",[^"]*?:"(?<secret>[^"]+)"""").find(script)
            ?: throw AuthException("TV script has no client identity; the pattern needs updating")
        return ClientIdentity(m.groups["id"]!!.value, m.groups["secret"]!!.value)
    }

    private fun get(url: String): String {
        val req = Request.Builder().url(url)
            .header("User-Agent", ClientProfiles.TV_SIGN_IN_PAGE_USER_AGENT)
            .header("Referer", "$BASE/tv")
            .header("Accept-Language", "en-US")
            .build()
        http.newCall(req).execute().use {
            if (!it.isSuccessful) throw AuthException("GET failed with HTTP ${it.code}")
            return it.body!!.string()
        }
    }

    private fun post(path: String, body: JsonObject): Pair<Int, JsonObject> {
        val req = Request.Builder().url(BASE + path)
            .post(body.toString().toRequestBody(jsonType)).build()
        http.newCall(req).execute().use {
            val text = it.body?.string().orEmpty()
            val obj = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrDefault(JsonObject(emptyMap()))
            return it.code to obj
        }
    }

    fun requestDeviceCode(): DeviceCode {
        val (code, obj) = post("/o/oauth2/device/code", buildJsonObject {
            put("client_id", identity.id)
            put("scope", SCOPE)
            put("device_id", UUID.randomUUID().toString())
            put("device_model", "ytlr::")
        })
        if (code != 200) throw AuthException("device code request failed with HTTP $code")
        fun s(k: String) = obj[k]?.jsonPrimitive?.contentOrNull ?: throw AuthException("device code response lacks $k")
        return DeviceCode(
            deviceCode = s("device_code"),
            userCode = s("user_code"),
            verificationUrl = s("verification_url"),
            intervalSeconds = obj["interval"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 5,
            expiresInSeconds = obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 1800,
        )
    }

    /** One poll. Returns null while approval is pending; throws on denial or expiry. [slowDown] is set when asked to back off. */
    fun pollOnce(device: DeviceCode, onSlowDown: () -> Unit = {}): TokenGrant? {
        val (_, obj) = post("/o/oauth2/token", buildJsonObject {
            put("client_id", identity.id)
            put("client_secret", identity.secret)
            put("code", device.deviceCode)
            put("grant_type", "http://oauth.net/grant_type/device/1.0")
        })
        return when (val err = obj["error"]?.jsonPrimitive?.contentOrNull) {
            null -> grant(obj)
            "authorization_pending" -> null
            "slow_down" -> { onSlowDown(); null }
            else -> throw AuthException("sign-in ended: $err")
        }
    }

    fun refresh(refreshToken: String): TokenGrant {
        val (code, obj) = post("/o/oauth2/token", buildJsonObject {
            put("client_id", identity.id)
            put("client_secret", identity.secret)
            put("refresh_token", refreshToken)
            put("grant_type", "refresh_token")
        })
        val err = obj["error"]?.jsonPrimitive?.contentOrNull
        if (err != null || code != 200) throw AuthException("refresh failed: ${err ?: "HTTP $code"}", tokenRejected = err == "invalid_grant")
        return grant(obj)
    }

    /**
     * Revokes the grant behind [token] (access or refresh token), as YouTube.js `revokeCredentials` does
     * (read 17 Dec 2026): POST `/o/oauth2/revoke?token=...`, no body. Returns the HTTP code; no retry.
     */
    fun revoke(token: String): Int {
        val url = "$BASE/o/oauth2/revoke".toHttpUrl().newBuilder().addQueryParameter("token", token).build()
        val req = Request.Builder().url(url).post(ByteArray(0).toRequestBody(null)).build()
        http.newCall(req).execute().use { return it.code }
    }

    private fun grant(obj: JsonObject) = TokenGrant(
        accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull ?: throw AuthException("token response lacks access token"),
        refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull,
        expiresInSeconds = obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 3600,
    )

    private companion object {
        const val BASE = "https://www.youtube.com"
        const val SCOPE = "http://gdata.youtube.com https://www.googleapis.com/auth/youtube-paid-content"
    }
}
