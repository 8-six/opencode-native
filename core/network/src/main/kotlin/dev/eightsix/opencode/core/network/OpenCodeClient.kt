package dev.eightsix.opencode.core.network

import dev.eightsix.opencode.core.model.ServerInfo
import dev.eightsix.opencode.core.model.ServerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Minimal opencode HTTP client. The full surface (every `/api` operation, SSE, WebSockets)
 * is specified in docs/spec/05-networking.md; this is the seed it grows from.
 */
class OpenCodeClient(
    private val http: OkHttpClient,
    private val profile: ServerProfile,
    private val password: String?,
    private val json: Json = DefaultJson,
) {
    suspend fun info(): ServerInfo = get("/api/info")

    private suspend inline fun <reified T> get(path: String): T =
        withContext(Dispatchers.IO) {
            val request =
                Request
                    .Builder()
                    .url(profile.baseUrl.trimEnd('/') + path)
                    .apply { password?.let { header("Authorization", Credentials.basic(profile.username, it)) } }
                    .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw OpenCodeHttpException(response.code, response.body.string())
                json.decodeFromString<T>(response.body.string())
            }
        }

    companion object {
        val DefaultJson =
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
                coerceInputValues = true
            }
    }
}

class OpenCodeHttpException(
    val code: Int,
    body: String,
) : RuntimeException("HTTP $code: ${body.take(200)}")
