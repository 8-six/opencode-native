package dev.eightsix.opencode.core.data.connection

import dev.eightsix.opencode.core.common.ApplicationScope
import dev.eightsix.opencode.core.datastore.SecretStore
import dev.eightsix.opencode.core.datastore.ServerStore
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.network.AuthInterceptor
import dev.eightsix.opencode.core.network.UserAgentInterceptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves and caches one [ServerConnection] per server (02 §3). The SSE stream runs while the app
 * is in the foreground (or a sync service holds it) and closes 30 s after the last UI stops (02 §6).
 */
@Singleton
class ConnectionManager
    @Inject
    constructor(
        private val baseClient: OkHttpClient,
        private val servers: ServerStore,
        private val secrets: SecretStore,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private val connections = ConcurrentHashMap<String, ServerConnection>()
        private var graceJob: Job? = null
        private var foreground = false

        /** The connection for [serverId]; created on first use from the saved profile. */
        suspend fun connection(serverId: String): ServerConnection? {
            connections[serverId]?.let { return it }
            val profile =
                servers.state
                    .first()
                    .profiles
                    .firstOrNull { it.id == serverId } ?: return null
            return connections.getOrPut(serverId) { create(profile) }.also { if (foreground) it.start() }
        }

        fun createFor(profile: ServerProfile): ServerConnection = create(profile)

        /** Drops the cached connection (profile edited or removed). */
        fun invalidate(serverId: String) {
            connections.remove(serverId)?.stop()
        }

        /** Called from the process lifecycle: STOP closes streams after a 30 s grace period. */
        fun setForeground(value: Boolean) {
            foreground = value
            graceJob?.cancel()
            if (value) {
                connections.values.forEach { it.start().also { _ -> it.retryNow() } }
            } else {
                graceJob =
                    scope.launch {
                        delay(GRACE_MS)
                        connections.values.forEach(ServerConnection::stop)
                    }
            }
        }

        fun retryAll() = connections.values.forEach(ServerConnection::retryNow)

        private fun create(profile: ServerProfile): ServerConnection {
            val secret = secrets.get(SecretStore.serverKey(profile.id))
            val client =
                baseClient
                    .newBuilder()
                    .addInterceptor(AuthInterceptor({ profile.username }, { secret }))
                    .addInterceptor(UserAgentInterceptor("opencode-native/${android.os.Build.VERSION.SDK_INT}"))
                    .build()
            return ServerConnection(profile, client, scope)
        }

        private companion object {
            const val GRACE_MS = 30_000L
        }
    }
