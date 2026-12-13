package dev.eightsix.opencode.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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

/**
 * Helper for discriminated unions: pick a serializer from a string field, with a fallback. [tags] lists the known tags so a
 * value can be written back with its tag (the offline cache reads what it wrote).
 */
abstract class DiscriminatedSerializer<T : Any>(
    baseClass: kotlin.reflect.KClass<T>,
    private val field: String,
    private val tags: List<String>,
    private val choose: (String?, JsonObject) -> KSerializer<out T>,
) : KSerializer<T> {
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class, kotlinx.serialization.InternalSerializationApi::class)
    override val descriptor: kotlinx.serialization.descriptors.SerialDescriptor =
        kotlinx.serialization.descriptors.buildSerialDescriptor(
            baseClass.qualifiedName ?: "union",
            kotlinx.serialization.descriptors.PolymorphicKind.SEALED,
        )

    @Suppress("UNCHECKED_CAST")
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): T {
        val input = decoder as kotlinx.serialization.json.JsonDecoder
        val element = input.decodeJsonElement()
        return input.json.decodeFromJsonElement(selectDeserializer(element) as KSerializer<T>, element)
    }

    private fun selectDeserializer(element: JsonElement): KSerializer<out T> {
        val obj = element as? JsonObject ?: JsonObject(emptyMap())
        val tag = (obj[field] as? JsonPrimitive)?.contentOrNull
        return choose(tag, obj)
    }

    @Suppress("UNCHECKED_CAST")
    override fun serialize(
        encoder: kotlinx.serialization.encoding.Encoder,
        value: T,
    ) {
        val json = (encoder as kotlinx.serialization.json.JsonEncoder).json
        val empty = JsonObject(emptyMap())
        for (tag in tags) {
            val encoded =
                try {
                    json.encodeToJsonElement(choose(tag, empty) as KSerializer<T>, value)
                } catch (_: kotlinx.serialization.SerializationException) {
                    continue
                }
            encoder.encodeJsonElement(JsonObject(mapOf(field to JsonPrimitive(tag)) + (encoded as? JsonObject).orEmpty()))
            return
        }
        encoder.encodeJsonElement(json.encodeToJsonElement(choose(null, empty) as KSerializer<T>, value))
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
