package dev.eightsix.opencode.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.connection.ConnectionState
import dev.eightsix.opencode.core.data.connection.ServerConnection
import dev.eightsix.opencode.core.model.Project
import dev.eightsix.opencode.core.model.SessionInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SessionRow(
    val session: SessionInfo,
    val busy: Boolean,
    val needsInput: Boolean,
    val pinned: Boolean = false,
)

sealed interface HomeEvent {
    data class Unarchived(
        val sessionId: String,
    ) : HomeEvent

    data class Error(
        val error: AppError,
    ) : HomeEvent
}

data class HomeState(
    val connection: ConnectionState = ConnectionState.Connecting,
    val rows: List<SessionRow> = emptyList(),
    val projects: List<Project> = emptyList(),
    val serverName: String = "",
)

@HiltViewModel(assistedFactory = HomeViewModel.Factory::class)
class HomeViewModel
    @AssistedInject
    constructor(
        @Assisted private val serverId: String,
        private val manager: ConnectionManager,
        private val servers: dev.eightsix.opencode.core.data.connection.ServerRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(serverId: String): HomeViewModel
        }

        private val connection = MutableStateFlow<ServerConnection?>(null)
        val error = MutableStateFlow<AppError?>(null)

        /** Sessions archived on the server, loaded on demand for the Archived list. */
        val archived = MutableStateFlow<List<SessionRow>>(emptyList())
        val archivedError = MutableStateFlow<AppError?>(null)
        val archivedLoading = MutableStateFlow(false)

        private val _events = Channel<HomeEvent>(Channel.BUFFERED)
        val events = _events.receiveAsFlow()

        private val archiver =
            SessionArchiver(
                update = { id, archived ->
                    val conn = connection.value ?: throw AppError.NotFound()
                    conn.api.sessionUpdate(id, archived = archived)
                },
                afterUnarchive = { id ->
                    archived.value = archived.value.filterNot { it.session.id == id }
                    val conn = connection.value
                    if (conn != null) {
                        try {
                            conn.live.putSessions(conn.api.sessionList().data)
                        } catch (
                            @Suppress("SwallowedException") _: Throwable,
                        ) {
                            // The update succeeded; a stale list refresh is not worth failing the unarchive for.
                        }
                    }
                },
                onUnarchived = { id -> viewModelScope.launch { _events.send(HomeEvent.Unarchived(id)) } },
                onError = { error -> viewModelScope.launch { _events.send(HomeEvent.Error(error)) } },
            )

        fun loadArchived() {
            val conn = connection.value ?: return
            if (archivedLoading.value) return
            archivedLoading.value = true
            archivedError.value = null
            viewModelScope.launch {
                try {
                    val list = conn.api.sessionList(archived = true, limit = 100).data
                    archived.value =
                        list.sortedByDescending { it.time.updated }.map { SessionRow(it, busy = false, needsInput = false) }
                } catch (c: CancellationException) {
                    throw c
                } catch (t: Throwable) {
                    archivedError.value = t as? AppError ?: AppError.Network(java.io.IOException(t))
                } finally {
                    archivedLoading.value = false
                }
            }
        }

        fun archiveAgain(sessionId: String) {
            if (connection.value == null) return
            viewModelScope.launch { archiver.archiveAgain(sessionId) }
        }

        fun unarchive(sessionId: String) {
            if (connection.value == null) return
            viewModelScope.launch { archiver.unarchive(sessionId) }
        }

        init {
            viewModelScope.launch {
                connection.value = manager.connection(serverId)?.also { it.start() }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val state: StateFlow<HomeState> =
            connection
                .flatMapLatest { conn ->
                    if (conn == null) {
                        flowOf(HomeState())
                    } else {
                        combine(base(conn), servers.pinnedSessions(serverId)) { home, pins ->
                            home.copy(rows = home.rows.map { it.copy(pinned = it.session.id in pins) }.sortedByDescending { it.pinned })
                        }
                    }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

        private fun base(conn: ServerConnection): kotlinx.coroutines.flow.Flow<HomeState> =
            combine(conn.state, conn.live.sessions, conn.live.statuses, conn.live.permissions, conn.live.projects) {
                state,
                sessions,
                statuses,
                permissions,
                projects,
                ->
                val waiting = permissions.map { it.sessionID }.toSet()
                HomeState(
                    connection = state,
                    rows =
                        sessions.values
                            .filter { it.parentID == null && !it.isArchived }
                            .sortedByDescending { it.time.updated }
                            .map { SessionRow(it, statuses[it.id]?.isBusy == true, it.id in waiting) },
                    projects = projects,
                    serverName = conn.profile.name,
                )
            }

        fun retry() = connection.value?.retryNow()

        fun togglePin(sessionId: String) {
            viewModelScope.launch { servers.togglePin(serverId, sessionId) }
        }

        fun createSession(
            directory: String,
            onCreate: (String) -> Unit,
        ) {
            val conn = connection.value ?: return
            viewModelScope.launch {
                try {
                    val created = conn.api.sessionCreate(directory)
                    conn.live.putSession(created)
                    dev.eightsix.opencode.core.data.session.FreshSessions
                        .add(created.id)
                    onCreate(created.id)
                } catch (e: AppError) {
                    error.value = e
                } catch (e: java.io.IOException) {
                    error.value = AppError.Network(e)
                }
            }
        }
    }

/** Serialises archive/unarchive updates per session so an Undo arriving during a slow unarchive ends archived. */
internal class SessionArchiver(
    private val update: suspend (String, Boolean) -> Unit,
    private val afterUnarchive: suspend (String) -> Unit,
    private val onUnarchived: (String) -> Unit,
    private val onError: (AppError) -> Unit,
) {
    private val locks = mutableMapOf<String, Mutex>()

    private fun lockFor(sessionId: String): Mutex = synchronized(locks) { locks.getOrPut(sessionId) { Mutex() } }

    private fun Throwable.asAppError(): AppError = this as? AppError ?: AppError.Network(java.io.IOException(this))

    suspend fun unarchive(sessionId: String) {
        lockFor(sessionId).withLock {
            try {
                update(sessionId, false)
                afterUnarchive(sessionId)
                onUnarchived(sessionId)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                onError(t.asAppError())
            }
        }
    }

    suspend fun archiveAgain(sessionId: String) {
        lockFor(sessionId).withLock {
            try {
                update(sessionId, true)
                afterUnarchive(sessionId)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                onError(t.asAppError())
            }
        }
    }
}
