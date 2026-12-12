package dev.eightsix.opencode.core.data.notify

import dev.eightsix.opencode.core.common.ApplicationScope
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.connection.ServerConnection
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Posts a notification when a session needs input or finishes while the app is in the background (08 §8). */
@Singleton
class NotificationWatcher
    @Inject
    constructor(
        private val manager: ConnectionManager,
        private val prefs: AppPrefsStore,
        private val notifier: Notifier,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private var started = false

        @OptIn(ExperimentalCoroutinesApi::class)
        fun start() {
            if (started) return
            started = true
            scope.launch {
                manager.connections.collectLatest { map -> coroutineScope { map.values.forEach { launch { watch(it) } } } }
            }
        }

        private suspend fun watch(conn: ServerConnection) =
            coroutineScope {
                launch {
                    var seen: Set<String>? = null
                    conn.live.permissions.collect { list ->
                        val before = seen
                        seen = list.map { it.id }.toSet()
                        if (before != null) list.filter { it.id !in before }.forEach { needsYou(conn, it.sessionID) }
                    }
                }
                launch {
                    var seen: Set<String>? = null
                    conn.live.forms.collect { list ->
                        val before = seen
                        seen = list.map { it.id }.toSet()
                        if (before != null) list.filter { it.id !in before }.forEach { needsYou(conn, it.sessionID) }
                    }
                }
                launch {
                    var busy = emptySet<String>()
                    conn.live.statuses.collect { map ->
                        val now = map.filterValues { it.isBusy }.keys
                        (busy - now).forEach { finished(conn, it) }
                        busy = now
                    }
                }
            }

        private suspend fun needsYou(
            conn: ServerConnection,
            sessionId: String,
        ) {
            if (manager.isForeground || !prefs.prefs.first().notifyNeedsYou) return
            notifier.needsYou(conn.profile.id, conn.profile.name, title(conn, sessionId), sessionId)
        }

        private suspend fun finished(
            conn: ServerConnection,
            sessionId: String,
        ) {
            if (manager.isForeground || !prefs.prefs.first().notifyFinished) return
            notifier.finished(conn.profile.id, conn.profile.name, title(conn, sessionId), sessionId)
        }

        private fun title(
            conn: ServerConnection,
            sessionId: String,
        ): String =
            conn.live.sessions.value[sessionId]
                ?.title
                ?.takeIf { it.isNotBlank() } ?: sessionId
    }
