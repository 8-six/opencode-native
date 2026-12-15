package dev.eightsix.opencode.core.data.connection

import dev.eightsix.opencode.core.common.ApplicationScope
import dev.eightsix.opencode.core.datastore.SecretStore
import dev.eightsix.opencode.core.datastore.ServerStore
import dev.eightsix.opencode.core.datastore.cache.JsonCache
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.network.AuthInterceptor
import dev.eightsix.opencode.core.network.UserAgentInterceptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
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
        private val cache: JsonCache,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private val byId = ConcurrentHashMap<String, ServerConnection>()
        private val _connections = MutableStateFlow<Map<String, ServerConnection>>(emptyMap())
        private var graceJob: Job? = null

        @Volatile private var foreground = false
        private var hold = false

        /** Every connection created so far; changes when one is added or dropped. */
        val connections: StateFlow<Map<String, ServerConnection>> = _connections.asStateFlow()

        val isForeground: Boolean get() = foreground

        /** While true (a sync service is running) the streams stay open in the background. */
        fun holdInBackground(value: Boolean) {
            hold = value
            if (value) graceJob?.cancel()
        }

        /** Opens a connection to every saved server. */
        suspend fun startAll() {
            servers.state
                .first()
                .profiles
                .forEach { connection(it.id)?.start() }
        }

        /** True when any session on any connection is running. */
        fun anyBusy(): Boolean =
            byId.values.any { c ->
                c.live.statuses.value.values
                    .any { it.isBusy }
            }

        /** The connection for [serverId]; created on first use from the saved profile. */
        suspend fun connection(serverId: String): ServerConnection? {
            byId[serverId]?.let { return it }
            val profile =
                servers.state
                    .first()
                    .profiles
                    .firstOrNull { it.id == serverId } ?: return null
            return byId.getOrPut(serverId) { create(profile) }.also {
                _connections.value = byId.toMap()
                if (foreground || hold) it.start()
            }
        }

        fun createFor(profile: ServerProfile): ServerConnection = create(profile)

        /** Drops the cached connection (profile edited or removed). */
        fun invalidate(serverId: String) {
            byId.remove(serverId)?.stop()
            _connections.value = byId.toMap()
        }

        /** Called from the process lifecycle: STOP closes streams after a 30 s grace period. */
        fun setForeground(value: Boolean) {
            foreground = value
            graceJob?.cancel()
            if (value) {
                byId.values.forEach { it.start().also { _ -> it.retryNow() } }
            } else {
                graceJob =
                    scope.launch {
                        delay(GRACE_MS)
                        if (!hold) byId.values.forEach(ServerConnection::stop)
                    }
            }
        }

        fun retryAll() = byId.values.forEach(ServerConnection::retryNow)

        private fun create(profile: ServerProfile): ServerConnection {
            val secret = secrets.get(SecretStore.serverKey(profile.id))
            val client =
                baseClient
                    .newBuilder()
                    .addInterceptor(AuthInterceptor({ profile.username }, { secret }))
                    .addInterceptor(UserAgentInterceptor("opencode-native/${android.os.Build.VERSION.SDK_INT}"))
                    .build()
            return ServerConnection(profile, client, scope).also { conn ->
                scope.launch {
                    val cached = cache.sessions(profile.id)
                    if (conn.live.sessions.value
                            .isEmpty()
                    ) {
                        conn.live.putSessions(cached)
                    }
                    conn.live.sessions
                        .debounce(CACHE_DEBOUNCE_MS)
                        .collect { cache.putSessions(profile.id, it.values) }
                }
            }
        }

        private companion object {
            const val GRACE_MS = 30_000L
            const val CACHE_DEBOUNCE_MS = 2_000L
        }
    }
