package dev.eightsix.opencode.core.model

import kotlinx.serialization.Serializable

/** A saved opencode server the app can connect to. Secrets are stored separately (see spec §4.3). */
@Serializable
data class ServerProfile(
    val id: String,
    val name: String,
    val baseUrl: String,
    val username: String = DEFAULT_USERNAME,
    val transport: ServerTransport = ServerTransport.Direct,
) {
    companion object {
        const val DEFAULT_USERNAME = "opencode"
    }
}

@Serializable
enum class ServerTransport { Direct, Relay }
