package dev.eightsix.opencode.core.ui

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation 3 keys (03). */
@Serializable
data object ServerListRoute : NavKey

@Serializable
data class AddServerRoute(
    val link: String? = null,
    val scan: Boolean = false,
) : NavKey

@Serializable
data class HomeRoute(
    val serverId: String,
) : NavKey

@Serializable
data class IntegrationsRoute(
    val serverId: String,
) : NavKey

@Serializable
data class McpRoute(
    val serverId: String,
) : NavKey

@Serializable
data class MemoryRoute(
    val serverId: String,
) : NavKey

@Serializable
data class SessionRoute(
    val serverId: String,
    val sessionId: String,
) : NavKey

@Serializable
data object SettingsRoute : NavKey

@Serializable
data class EditServerRoute(
    val serverId: String,
) : NavKey

@Serializable
data object OnboardingRoute : NavKey

@Serializable
data class ServerSettingsRoute(
    val serverId: String,
) : NavKey

@Serializable
data class FilesRoute(
    val serverId: String,
    val directory: String,
    val file: String? = null,
    val picker: Boolean = false,
) : NavKey

@Serializable
data class TerminalRoute(
    val serverId: String,
    val sessionId: String,
) : NavKey
