package dev.eightsix.opencode.core.model

import kotlinx.serialization.Serializable

/** `GET /api/info` response (`ServerInfo`). Unknown fields are ignored by the client's Json. */
@Serializable
data class ServerInfo(
    val version: String,
    val pid: Int? = null,
    val hostname: String? = null,
    val urls: List<String> = emptyList(),
)
