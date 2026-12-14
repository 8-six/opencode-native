package dev.eightsix.opencode.core.data.session

import dev.eightsix.opencode.core.model.ServerEvent
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class SessionGoal(
    val objective: String,
    val status: String,
    val reason: String?,
)

internal fun parseGoal(value: JsonElement?): SessionGoal? {
    val obj = value as? JsonObject ?: return null
    val status = (obj["status"] as? JsonPrimitive)?.contentOrNull ?: return null
    if (status !in setOf("active", "paused", "complete")) return null
    val objective = (obj["objective"] as? JsonPrimitive)?.contentOrNull ?: return null
    val reason = (obj["reason"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    return SessionGoal(objective, status, reason)
}

internal fun goalSnapshot(value: JsonElement): SessionGoal? {
    val root = value as? JsonObject ?: return null
    val data = root["data"] as? JsonObject
    return parseGoal(root["output"] ?: data?.get("output"))
}

internal fun goalEvent(
    event: ServerEvent,
    sessionId: String,
): Pair<Boolean, SessionGoal?> {
    if (event.type != "rpc.opencode.goal.changed") return false to null
    val root = event.data
    val payload = if ("sessionID" in root) root else root["data"] as? JsonObject ?: return false to null
    if ((payload["sessionID"] as? JsonPrimitive)?.contentOrNull != sessionId || "goal" !in payload) return false to null
    return true to parseGoal(payload["goal"])
}
