package dev.eightsix.opencode.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.connection.ServerConnection
import dev.eightsix.opencode.core.model.McpServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException

data class McpUiState(
    val servers: List<McpServer> = emptyList(),
    val loading: Boolean = true,
    val error: AppError? = null,
)

@HiltViewModel(assistedFactory = McpViewModel.Factory::class)
class McpViewModel
    @AssistedInject
    constructor(
        @Assisted private val serverId: String,
        private val manager: ConnectionManager,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(serverId: String): McpViewModel
        }

        private var connection: ServerConnection? = null
        private val requests = Mutex()
        private val _state = MutableStateFlow(McpUiState())
        val state: StateFlow<McpUiState> = _state.asStateFlow()

        init {
            refresh()
        }

        fun refresh() {
            viewModelScope.launch { load() }
        }

        fun connect(name: String) {
            changeConnection { it.api.mcpConnect(name) }
        }

        /** Adds a local server (a command line) or a remote one (a URL) to the config and connects it. */
        fun add(
            name: String,
            remote: Boolean,
            target: String,
        ) {
            val config =
                buildJsonObject {
                    if (remote) {
                        put("type", "remote")
                        put("url", target)
                    } else {
                        put("type", "local")
                        put("command", JsonArray(target.trim().split(Regex("\\s+")).map(::JsonPrimitive)))
                    }
                }
            changeConnection { it.api.experimentalMcpAdd(name, buildJsonObject { put("config", config) }) }
        }

        fun remove(name: String) {
            changeConnection { it.api.experimentalMcpRemove(name) }
        }

        fun disconnect(name: String) {
            changeConnection { it.api.mcpDisconnect(name) }
        }

        private fun changeConnection(change: suspend (ServerConnection) -> Unit) {
            if (state.value.loading) return
            viewModelScope.launch { load(change) }
        }

        private suspend fun load(change: (suspend (ServerConnection) -> Unit)? = null) {
            requests.withLock {
                _state.value = state.value.copy(loading = true, error = null)
                try {
                    val conn = serverConnection()
                    change?.invoke(conn)
                    _state.value = McpUiState(servers = conn.api.mcpList(), loading = false)
                } catch (error: AppError) {
                    _state.value = state.value.copy(loading = false, error = error)
                } catch (error: IOException) {
                    _state.value = state.value.copy(loading = false, error = AppError.Network(error))
                } catch (_: SerializationException) {
                    _state.value = state.value.copy(loading = false, error = AppError.Server(tag = null))
                }
            }
        }

        private suspend fun serverConnection(): ServerConnection {
            connection?.let { return it }
            val conn = manager.connection(serverId) ?: throw AppError.NotFound()
            connection = conn
            viewModelScope.launch {
                val changes = conn.events.filter { it.type == "mcp.status.changed" || it.type == "mcp.resources.changed" }
                merge(conn.resyncs, changes.map { Unit }).conflate().collect { load() }
            }
            conn.start()
            return conn
        }
    }
