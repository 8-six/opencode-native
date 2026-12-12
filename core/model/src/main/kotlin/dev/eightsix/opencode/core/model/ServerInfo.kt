package dev.eightsix.opencode.core.model

import kotlinx.serialization.Serializable

/** `GET /api/info` response (`ServerInfo`). */
@Serializable
data class ServerInfo(
    val version: String,
    val pid: Int? = null,
    val hostname: String? = null,
    val urls: List<String> = emptyList(),
    val paths: ServerPaths? = null,
    val capabilities: ServerCapabilities? = null,
)

@Serializable
data class ServerPaths(
    val tmp: String? = null,
)

@Serializable
data class ServerCapabilities(
    val persistentPty: Boolean? = null,
)

/** `GET /auth/connect/{code}` response. */
@Serializable
data class PairingSession(
    val token: String,
)

/** `POST /api/pair` response. */
@Serializable
data class PairingCode(
    val code: String,
    val expires_in: Long = 0,
)
