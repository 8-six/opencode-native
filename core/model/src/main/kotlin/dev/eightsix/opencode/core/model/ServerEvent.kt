package dev.eightsix.opencode.core.model

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * One decoded frame of `GET /api/event` (`V2Event`). `data` stays raw JSON; typed accessors
 * decode what each consumer needs, so a new server event type never breaks the stream
 * (unknown types are just carried through).
 */
data class ServerEvent(
    val type: String,
    val id: String?,
    val created: Long,
    val data: JsonObject,
    val seq: Long?,
    val aggregateId: String?,
    val directory: String?,
) {
    val sessionId: String? get() = data.str("sessionID") ?: data.obj("form")?.str("sessionID")

    companion object {
        fun parse(
            json: kotlinx.serialization.json.Json,
            text: String,
        ): ServerEvent? {
            val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return null
            val type = root.str("type") ?: return null
            val durable = root.obj("durable")
            return ServerEvent(
                type = type,
                id = root.str("id"),
                created = (root["created"] as? JsonPrimitive)?.longOrNull ?: 0L,
                data = root.obj("data") ?: JsonObject(emptyMap()),
                seq = (durable?.get("seq") as? JsonPrimitive)?.longOrNull,
                aggregateId = durable?.str("aggregateID"),
                directory = root.obj("location")?.str("directory"),
            )
        }
    }
}

fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

fun JsonElement?.asObject(): JsonObject? = this as? JsonObject
