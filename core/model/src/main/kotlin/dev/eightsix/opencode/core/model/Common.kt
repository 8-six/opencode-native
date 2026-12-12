package dev.eightsix.opencode.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

typealias RawJson = JsonObject

@Serializable
data class Location(
    val directory: String,
)

@Serializable
data class ModelRef(
    val id: String,
    val providerID: String,
    val variant: String? = null,
)

@Serializable
data class CacheUsage(
    val read: Double = 0.0,
    val write: Double = 0.0,
)

@Serializable
data class TokenUsage(
    val input: Double = 0.0,
    val output: Double = 0.0,
    val reasoning: Double = 0.0,
    val cache: CacheUsage = CacheUsage(),
) {
    val total: Double get() = input + output + reasoning + cache.read + cache.write
}

@Serializable
data class StructuredError(
    val type: String = "unknown",
    val message: String = "",
    val status: Int? = null,
    val response: ErrorResponse? = null,
    val retryAfterMs: Long? = null,
)

@Serializable
data class ErrorResponse(
    val body: String = "",
)

@Serializable
data class PermissionRule(
    val action: String,
    val resource: String,
    val effect: String,
)

/** `{ data: T }` envelope used by most responses. */
@Serializable
data class DataEnvelope<T>(
    val data: T,
)

@Serializable
data class Page<T>(
    val data: List<T> = emptyList(),
    val cursor: PageCursor = PageCursor(),
)

@Serializable
data class PageCursor(
    val previous: String? = null,
    val next: String? = null,
)

/** Helper for discriminated unions: pick a serializer from a string field, with a fallback. */
abstract class DiscriminatedSerializer<T : Any>(
    baseClass: kotlin.reflect.KClass<T>,
    private val field: String,
    private val choose: (String?, JsonObject) -> KSerializer<out T>,
) : JsonContentPolymorphicSerializer<T>(baseClass) {
    override fun selectDeserializer(element: JsonElement): KSerializer<out T> {
        val obj = element as? JsonObject ?: JsonObject(emptyMap())
        val tag = (obj[field] as? JsonPrimitive)?.contentOrNull
        return choose(tag, obj)
    }
}

internal fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

internal fun JsonElement.stringOrNull(): String? = runCatching { jsonPrimitive.contentOrNull }.getOrNull()

val OcJson: Json =
    Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = false
        isLenient = true
    }
