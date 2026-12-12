package dev.eightsix.opencode.core.data.connection

/** Per-server connection health (04 §6). */
sealed interface ConnectionState {
    data object Connecting : ConnectionState

    data class Connected(
        val version: String,
        val latencyMs: Long,
    ) : ConnectionState

    data class Reconnecting(
        val attempt: Int,
        val nextInMs: Long,
    ) : ConnectionState

    data class Offline(
        val reason: String?,
    ) : ConnectionState

    data object Unauthorized : ConnectionState

    val isConnected: Boolean get() = this is Connected
}
