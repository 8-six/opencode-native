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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionRow(
    val session: SessionInfo,
    val busy: Boolean,
    val needsInput: Boolean,
)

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
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(serverId: String): HomeViewModel
        }

        private val connection = MutableStateFlow<ServerConnection?>(null)
        val error = MutableStateFlow<AppError?>(null)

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
                    }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

        fun retry() = connection.value?.retryNow()

        fun createSession(
            directory: String,
            onCreate: (String) -> Unit,
        ) {
            val conn = connection.value ?: return
            viewModelScope.launch {
                try {
                    val created = conn.api.sessionCreate(directory)
                    conn.live.putSession(created)
                    onCreate(created.id)
                } catch (e: AppError) {
                    error.value = e
                } catch (e: java.io.IOException) {
                    error.value = AppError.Network(e)
                }
            }
        }
    }
