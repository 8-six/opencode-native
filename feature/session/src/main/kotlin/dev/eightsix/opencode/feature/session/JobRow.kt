package dev.eightsix.opencode.feature.session

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** A background job (experimental): shell, subagent, image, video or codemode. */
data class JobRow(
    val id: String,
    val kind: String,
    val status: String,
    val title: String,
    /** For subagent jobs, the session that holds the child conversation. */
    val childSessionId: String? = null,
) {
    val running: Boolean get() = status == "running"
}

internal fun parseJobs(response: JsonElement): List<JobRow> {
    val data = (response as? JsonObject)?.get("data") as? JsonArray ?: return emptyList()
    return data.mapNotNull { item ->
        val o = item as? JsonObject ?: return@mapNotNull null

        fun text(key: String) = (o[key] as? JsonPrimitive)?.contentOrNull
        JobRow(
            text("id") ?: return@mapNotNull null,
            text("kind").orEmpty(),
            text("status").orEmpty(),
            text("title") ?: text("description") ?: text("command").orEmpty(),
            text("childSessionID"),
        )
    }
}
