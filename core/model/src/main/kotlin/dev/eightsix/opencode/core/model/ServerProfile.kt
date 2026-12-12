package dev.eightsix.opencode.core.model

import kotlinx.serialization.Serializable

/**
 * A saved opencode server (04 §1). Secrets (password or pairing token) live in the secret store
 * under `server/<id>/secret`, never in this object.
 */
@Serializable
data class ServerProfile(
    val id: String,
    val name: String,
    val baseUrls: List<String>,
    val username: String = DEFAULT_USERNAME,
    val authKind: AuthKind = AuthKind.None,
    val createdAt: Long = 0L,
    val lastConnectedAt: Long = 0L,
    /** Seed colour (ARGB) used by the server avatar. */
    val color: Int = 0xFF4F46E5.toInt(),
    val notify: Boolean = true,
    val lastVersion: String? = null,
) {
    companion object {
        const val DEFAULT_USERNAME = "opencode"
    }
}

@Serializable
enum class AuthKind { None, Password, PairingToken }
