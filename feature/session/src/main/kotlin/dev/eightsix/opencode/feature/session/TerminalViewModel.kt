package dev.eightsix.opencode.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.OcResult
import dev.eightsix.opencode.core.common.ocResult
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.connection.ServerConnection
import dev.eightsix.opencode.core.data.terminal.PtyStream
import dev.eightsix.opencode.core.model.PtyInfo
import dev.eightsix.opencode.core.model.ShellInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** What the terminal screen shows: the lists, or one open terminal or shell output. */
data class TerminalUiState(
    val loading: Boolean = true,
    val ptys: List<PtyInfo> = emptyList(),
    val shells: List<ShellInfo> = emptyList(),
    val jobs: List<JobRow> = emptyList(),
    val openPty: PtyInfo? = null,
    val openShell: ShellInfo? = null,
    val output: String = "",
    val connected: Boolean = false,
    val error: AppError? = null,
)

/** A background job (experimental): shell, subagent, image, video or codemode. */
data class JobRow(
    val id: String,
    val kind: String,
    val status: String,
    val title: String,
)

@HiltViewModel(assistedFactory = TerminalViewModel.Factory::class)
class TerminalViewModel
    @AssistedInject
    constructor(
        @Assisted("server") private val serverId: String,
        @Assisted("session") private val sessionId: String,
        private val manager: ConnectionManager,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                @Assisted("server") serverId: String,
                @Assisted("session") sessionId: String,
            ): TerminalViewModel
        }

        private val _state = MutableStateFlow(TerminalUiState())
        val state: StateFlow<TerminalUiState> = _state.asStateFlow()

        private var connection: ServerConnection? = null
        private var directory: String = ""
        private var stream: PtyStream? = null
        private var follow: Job? = null

        init {
            refresh()
        }

        fun refresh() {
            viewModelScope.launch {
                val conn = connect() ?: return@launch
                report(
                    ocResult { conn.api.ptyList(directory) to conn.api.shellList(directory) },
                ) { (ptys, shells) -> _state.update { it.copy(loading = false, ptys = ptys, shells = shells, error = null) } }
                // Jobs are experimental: a server without them just shows an empty tab.
                val jobs = ocResult { parseJobs(conn.api.experimentalJobList(sessionID = sessionId, descendants = "true")) }
                _state.update { it.copy(jobs = (jobs as? OcResult.Success)?.value.orEmpty()) }
            }
        }

        fun newTerminal() {
            viewModelScope.launch {
                val conn = connect() ?: return@launch
                val title = "Terminal ${_state.value.ptys.size + 1}"
                report(ocResult { conn.api.ptyCreate(directory, directory, title) }) { openTerminal(it) }
            }
        }

        fun openTerminal(pty: PtyInfo) {
            val conn = connection ?: return
            closeOpen()
            val s = PtyStream(conn, directory, pty.id, viewModelScope)
            stream = s
            _state.update { it.copy(openPty = pty, output = "", connected = false) }
            follow =
                viewModelScope.launch {
                    launch { s.screen.collect { out -> _state.update { it.copy(output = out) } } }
                    launch { s.connected.collect { c -> _state.update { it.copy(connected = c) } } }
                }
            s.start()
        }

        fun input(text: String) {
            stream?.send(text)
        }

        fun resize(cols: Int) {
            val pty = _state.value.openPty ?: return
            val conn = connection ?: return
            viewModelScope.launch { ocResult { conn.api.ptyUpdate(directory, pty.id, rows = ROWS, cols = cols) } }
        }

        fun renameTerminal(
            pty: PtyInfo,
            title: String,
        ) {
            val conn = connection ?: return
            viewModelScope.launch {
                ocResult { conn.api.ptyUpdate(directory, pty.id, title = title) }
                refresh()
            }
        }

        fun closeTerminal(pty: PtyInfo) {
            val conn = connection ?: return
            viewModelScope.launch {
                ocResult { conn.api.ptyRemove(directory, pty.id) }
                refresh()
            }
        }

        fun openShell(shell: ShellInfo) {
            val conn = connection ?: return
            closeOpen()
            _state.update { it.copy(openShell = shell, output = "") }
            follow =
                viewModelScope.launch {
                    var cursor = 0L
                    val text = StringBuilder()
                    while (true) {
                        val page = ocResult { conn.api.shellOutput(directory, shell.id, cursor) }
                        if (page is OcResult.Success) {
                            text.append(page.value.output)
                            cursor = page.value.cursor
                            _state.update { it.copy(output = text.toString()) }
                            if (cursor < page.value.size) continue
                        }
                        val running =
                            (ocResult { conn.api.shellList(directory) } as? OcResult.Success)
                                ?.value
                                ?.firstOrNull { it.id == shell.id }
                                ?.status == "running"
                        if (!running) break
                        delay(POLL_MS)
                    }
                }
        }

        fun runShell(command: String) {
            val conn = connection ?: return
            viewModelScope.launch {
                report(ocResult { conn.api.shellCreate(directory, command, directory) }) { openShell(it) }
                refresh()
            }
        }

        fun cancelJob(job: JobRow) {
            val conn = connection ?: return
            viewModelScope.launch {
                ocResult { conn.api.experimentalJobCancel(job.id) }
                refresh()
            }
        }

        fun killShell(shell: ShellInfo) {
            val conn = connection ?: return
            viewModelScope.launch {
                ocResult { conn.api.shellRemove(directory, shell.id) }
                refresh()
            }
        }

        fun closeOpen() {
            follow?.cancel()
            follow = null
            stream?.close()
            stream = null
            _state.update { it.copy(openPty = null, openShell = null, output = "", connected = false) }
        }

        fun dismissError() = _state.update { it.copy(error = null) }

        override fun onCleared() {
            stream?.close()
        }

        private suspend fun connect(): ServerConnection? {
            connection?.let { return it }
            val conn = manager.connection(serverId) ?: return null
            conn.start()
            connection = conn
            directory =
                conn.live.sessions.value[sessionId]
                    ?.location
                    ?.directory
                    .orEmpty()
            return conn
        }

        private fun <T> report(
            result: OcResult<T>,
            onOk: (T) -> Unit,
        ) {
            when (result) {
                is OcResult.Success -> onOk(result.value)
                is OcResult.Failure -> _state.update { it.copy(loading = false, error = result.error) }
            }
        }

        private fun parseJobs(response: JsonElement): List<JobRow> {
            val data = (response as? JsonObject)?.get("data") as? JsonArray ?: return emptyList()
            return data.mapNotNull { item ->
                val o = item as? JsonObject ?: return@mapNotNull null

                fun text(key: String) = (o[key] as? JsonPrimitive)?.contentOrNull
                JobRow(
                    text("id") ?: return@mapNotNull null,
                    text("kind").orEmpty(),
                    text("status").orEmpty(),
                    text("title") ?: text("command").orEmpty(),
                )
            }
        }

        private companion object {
            const val ROWS = 30
            const val POLL_MS = 1_000L
        }
    }
