package dev.eightsix.opencode.core.network

import dev.eightsix.opencode.core.model.MemoryItem
import dev.eightsix.opencode.core.model.MemoryPage
import dev.eightsix.opencode.core.model.MemorySkill
import dev.eightsix.opencode.core.model.MemoryTag
import dev.eightsix.opencode.core.model.OcJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Client for the optional opencode-mem plugin web API (v2). The plugin runs a separate local HTTP
 * server (default port 4747); the app reaches it at a user-configured base URL and optional
 * Basic or Bearer credentials.
 */
class MemoryApi(
    private val http: OkHttpClient,
    private val baseUrl: () -> String,
    private val username: () -> String,
    private val secret: () -> String?,
) {
    private val jsonType = "application/json".toMediaType()

    private suspend fun Call.awaitResponse(): Response =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { cancel() }
            enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        cont.resume(response)
                    }
                },
            )
        }

    private suspend fun request(
        method: String,
        path: String,
        query: List<Pair<String, String?>> = emptyList(),
        body: JsonObject? = null,
    ): JsonElement {
        val raw = baseUrl().trim().trimEnd('/')
        if (raw.isEmpty()) throw IOException("Memory URL is not set")
        val url =
            (raw + path)
                .toHttpUrl()
                .newBuilder()
                .apply { query.forEach { (k, v) -> if (v != null) addQueryParameter(k, v) } }
                .build()
        val builder = Request.Builder().url(url)
        val auth = secret().orEmpty()
        if (auth.isNotEmpty()) {
            val user = username()
            builder.header(
                "Authorization",
                if (user.isEmpty()) "Bearer $auth" else Credentials.basic(user, auth),
            )
        }
        val payload =
            body?.let { OcJson.encodeToString(JsonElement.serializer(), it).toRequestBody(jsonType) }
                ?: if (method == "GET") null else ByteArray(0).toRequestBody(null)
        builder.method(method, payload)
        val response = http.newCall(builder.build()).awaitResponse()
        val text = response.use { r -> withContext(Dispatchers.IO) { r.body.string() } }
        if (!response.isSuccessful) {
            val detail =
                runCatching {
                    (OcJson.parseToJsonElement(text) as? JsonObject)
                        ?.str("error")
                }.getOrNull()
            throw IOException(detail ?: "HTTP ${response.code}")
        }
        if (text.isBlank()) return JsonNull
        val root = OcJson.parseToJsonElement(text) as? JsonObject ?: return JsonNull
        if (root["success"]?.asBool() == false) {
            throw IOException(root.str("error") ?: "Memory request failed")
        }
        return root["data"] ?: JsonNull
    }

    suspend fun health() {
        request("GET", "/api/v2/health")
    }

    suspend fun memories(
        tag: String? = null,
        page: Int = 1,
        pageSize: Int = 30,
    ): MemoryPage =
        parsePage(
            request(
                "GET",
                "/api/v2/memories",
                listOf("page" to page.toString(), "pageSize" to pageSize.toString(), "includePrompts" to "false", "tag" to tag),
            ),
        )

    suspend fun search(
        query: String,
        tag: String? = null,
        page: Int = 1,
        pageSize: Int = 30,
    ): MemoryPage =
        parsePage(
            request(
                "GET",
                "/api/v2/search",
                listOf("q" to query, "page" to page.toString(), "pageSize" to pageSize.toString(), "tag" to tag),
            ),
        )

    suspend fun tags(): List<MemoryTag> {
        val data = request("GET", "/api/v2/tags") as? JsonObject ?: return emptyList()
        val result = mutableListOf<MemoryTag>()
        for (group in listOf("project", "user")) {
            (data[group] as? JsonArray)?.forEach { element ->
                val o = element as? JsonObject ?: return@forEach
                val tag = o.str("tag") ?: return@forEach
                result +=
                    MemoryTag(
                        tag = tag,
                        displayName = o.str("displayName"),
                        projectName = o.str("projectName"),
                        projectPath = o.str("projectPath"),
                        userName = o.str("userName"),
                    )
            }
        }
        return result
    }

    suspend fun stats(): JsonObject = request("GET", "/api/v2/stats") as? JsonObject ?: JsonObject(emptyMap())

    suspend fun profile(): JsonObject = request("GET", "/api/v2/user-profile") as? JsonObject ?: JsonObject(emptyMap())

    suspend fun skills(): List<MemorySkill> {
        val data = request("GET", "/api/v2/skills") as? JsonObject ?: return emptyList()
        return (data["items"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.toSkill() }
    }

    suspend fun addMemory(
        content: String,
        containerTag: String,
        type: String? = null,
        tags: List<String> = emptyList(),
        displayName: String? = null,
    ) {
        request(
            "POST",
            "/api/v2/memories",
            body =
                buildJsonObject {
                    put("content", content)
                    put("containerTag", containerTag)
                    type?.takeIf { it.isNotBlank() }?.let { put("type", it) }
                    if (tags.isNotEmpty()) put("tags", JsonArray(tags.map(::JsonPrimitive)))
                    displayName?.takeIf { it.isNotBlank() }?.let { put("displayName", it) }
                },
        )
    }

    suspend fun updateMemory(
        id: String,
        content: String,
        type: String? = null,
        tags: List<String> = emptyList(),
    ) {
        request(
            "PUT",
            "/api/v2/memories/$id",
            body =
                buildJsonObject {
                    put("content", content)
                    type?.takeIf { it.isNotBlank() }?.let { put("type", it) }
                    put("tags", JsonArray(tags.map(::JsonPrimitive)))
                },
        )
    }

    suspend fun deleteMemory(id: String) {
        request("DELETE", "/api/v2/memories/$id")
    }

    suspend fun pinMemory(
        id: String,
        pinned: Boolean,
    ) {
        request("POST", if (pinned) "/api/v2/memories/$id/pin" else "/api/v2/memories/$id/unpin")
    }

    suspend fun createSkill(
        id: String,
        name: String,
        description: String?,
        content: String,
        autoinvoke: Boolean,
        enabled: Boolean,
        containerTag: String?,
    ) {
        request(
            "POST",
            "/api/v2/skills",
            body =
                buildJsonObject {
                    put("id", id)
                    put("name", name)
                    description?.takeIf { it.isNotBlank() }?.let { put("description", it) }
                    put("content", content)
                    put("autoinvoke", autoinvoke)
                    put("enabled", enabled)
                    if (containerTag != null) put("containerTag", containerTag)
                },
        )
    }

    suspend fun updateSkill(
        id: String,
        name: String,
        description: String?,
        content: String,
        autoinvoke: Boolean,
        enabled: Boolean,
        containerTag: String?,
    ) {
        request(
            "PUT",
            "/api/v2/skills/$id",
            body =
                buildJsonObject {
                    put("name", name)
                    description?.takeIf { it.isNotBlank() }?.let { put("description", it) }
                    put("content", content)
                    put("autoinvoke", autoinvoke)
                    put("enabled", enabled)
                    if (containerTag != null) put("containerTag", containerTag)
                },
        )
    }

    suspend fun deleteSkill(id: String) {
        request("DELETE", "/api/v2/skills/$id")
    }

    suspend fun markdownStatus(): JsonObject = request("GET", "/api/v2/markdown/status") as? JsonObject ?: JsonObject(emptyMap())

    private fun parsePage(data: JsonElement): MemoryPage {
        val o = data as? JsonObject ?: return MemoryPage(emptyList(), 0, 1, 0, 0)
        val items =
            (o["items"] as? JsonArray).orEmpty().mapNotNull { element ->
                val m = element as? JsonObject ?: return@mapNotNull null
                val id = m.str("id") ?: return@mapNotNull null
                val content = m.str("content") ?: return@mapNotNull null
                MemoryItem(
                    id = id,
                    content = content,
                    memoryType = m.str("memoryType") ?: m.str("type"),
                    tags = (m["tags"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
                    createdAt = m.str("createdAt"),
                    updatedAt = m.str("updatedAt"),
                    displayName = m.str("displayName"),
                    projectName = m.str("projectName"),
                    projectPath = m.str("projectPath"),
                    isPinned = m["isPinned"]?.asBool() == true,
                    similarity = (m["similarity"] as? JsonPrimitive)?.doubleOrNull,
                )
            }
        return MemoryPage(
            items = items,
            total = (o["total"] as? JsonPrimitive)?.intOrNull ?: items.size,
            page = (o["page"] as? JsonPrimitive)?.intOrNull ?: 1,
            pageSize = (o["pageSize"] as? JsonPrimitive)?.intOrNull ?: items.size,
            totalPages = (o["totalPages"] as? JsonPrimitive)?.intOrNull ?: 1,
        )
    }

    private fun JsonObject.toSkill(): MemorySkill? {
        val id = str("id") ?: return null
        return MemorySkill(
            id = id,
            name = str("name") ?: id,
            description = str("description"),
            content = str("content").orEmpty(),
            autoinvoke = this["autoinvoke"]?.asBool() == true,
            enabled = this["enabled"]?.asBool() != false,
            containerTag = str("containerTag"),
        )
    }

    private fun JsonObject.str(name: String): String? =
        when (val v = this[name]) {
            is JsonPrimitive -> v.contentOrNull
            else -> null
        }

    private fun JsonElement?.asBool(): Boolean? =
        when (this) {
            is JsonPrimitive -> booleanOrNull ?: contentOrNull?.toBooleanStrictOrNull()
            else -> null
        }
}
