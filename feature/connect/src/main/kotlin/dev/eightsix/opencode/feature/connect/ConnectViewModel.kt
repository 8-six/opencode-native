package dev.eightsix.opencode.feature.connect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.OcResult
import dev.eightsix.opencode.core.data.connection.ServerRepository
import dev.eightsix.opencode.core.data.pairing.PairingLinkParser
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.model.ServersState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddServerState(
    val busy: Boolean = false,
    val error: AppError? = null,
    val invalidLink: Boolean = false,
    val added: ServerProfile? = null,
)

data class EditServerState(
    val profile: ServerProfile? = null,
    val busy: Boolean = false,
    val testVersion: String? = null,
    val error: AppError? = null,
    val saved: Boolean = false,
)

/** Result of the last ping. [up] null means not checked yet. */
data class ServerHealth(
    val up: Boolean? = null,
    val ms: Long = 0,
    val version: String? = null,
    val auth: Boolean = false,
    val checking: Boolean = false,
)

private const val PING_INTERVAL_MS = 15_000L

@HiltViewModel
class ConnectViewModel
    @Inject
    constructor(
        private val repository: ServerRepository,
    ) : ViewModel() {
        val servers: StateFlow<ServersState?> =
            repository.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        private val _health = MutableStateFlow<Map<String, ServerHealth>>(emptyMap())
        val health: StateFlow<Map<String, ServerHealth>> = _health.asStateFlow()

        /** Pings every saved server now and then, so the list shows who is up and how fast. */
        fun pingAll() {
            viewModelScope.launch {
                while (true) {
                    val profiles = servers.value?.profiles.orEmpty()
                    profiles.map { p -> launch { ping(p) } }.forEach { it.join() }
                    kotlinx.coroutines.delay(PING_INTERVAL_MS)
                }
            }
        }

        private suspend fun ping(p: ServerProfile) {
            _health.update { it + (p.id to (it[p.id] ?: ServerHealth()).copy(checking = true)) }
            val start = System.nanoTime()
            val result = repository.test(p.baseUrls, p.username, repository.secretOf(p.id))
            val ms = (System.nanoTime() - start) / 1_000_000
            val next =
                when (result) {
                    is OcResult.Success -> ServerHealth(up = true, ms = ms, version = result.value)
                    is OcResult.Failure -> ServerHealth(up = false, auth = result.error is AppError.Unauthorized)
                }
            _health.update { it + (p.id to next) }
        }

        private val _add = MutableStateFlow(AddServerState())
        val add: StateFlow<AddServerState> = _add.asStateFlow()

        fun remove(id: String) {
            viewModelScope.launch { repository.remove(id) }
        }

        fun pair(raw: String) {
            val payload = PairingLinkParser.parse(raw)
            if (payload == null) {
                _add.update { it.copy(invalidLink = true, error = null) }
                return
            }
            run { repository.pair(payload) }
        }

        fun connect(
            name: String,
            url: String,
            username: String,
            password: String,
        ) {
            run { repository.addManual(name, url, username, password) }
        }

        private val _edit = MutableStateFlow(EditServerState())
        val edit: StateFlow<EditServerState> = _edit.asStateFlow()

        fun loadEdit(id: String) {
            viewModelScope.launch {
                val p =
                    repository.state
                        .first()
                        .profiles
                        .firstOrNull { it.id == id }
                _edit.value = EditServerState(profile = p)
            }
        }

        fun testEdit(
            urls: String,
            username: String,
            password: String,
        ) {
            val p = _edit.value.profile ?: return
            _edit.update { it.copy(busy = true, error = null, testVersion = null) }
            viewModelScope.launch {
                val secret = password.ifEmpty { repository.secretOf(p.id) }
                when (val r = repository.test(splitUrls(urls), username.ifBlank { ServerProfile.DEFAULT_USERNAME }, secret)) {
                    is OcResult.Success -> _edit.update { it.copy(busy = false, testVersion = r.value) }
                    is OcResult.Failure -> _edit.update { it.copy(busy = false, error = r.error) }
                }
            }
        }

        fun saveEdit(
            name: String,
            urls: String,
            username: String,
            password: String,
        ) {
            val p = _edit.value.profile ?: return
            _edit.update { it.copy(busy = true, error = null) }
            viewModelScope.launch {
                when (val r = repository.update(p.id, name, splitUrls(urls), username, password)) {
                    is OcResult.Success -> _edit.update { it.copy(busy = false, saved = true) }
                    is OcResult.Failure -> _edit.update { it.copy(busy = false, error = r.error) }
                }
            }
        }

        private fun splitUrls(text: String): List<String> = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

        fun consumed() = _add.update { AddServerState() }

        private fun run(block: suspend () -> OcResult<ServerProfile>) {
            if (_add.value.busy) return
            _add.value = AddServerState(busy = true)
            viewModelScope.launch {
                _add.value =
                    when (val r = block()) {
                        is OcResult.Success -> AddServerState(added = r.value)
                        is OcResult.Failure -> AddServerState(error = r.error)
                    }
            }
        }
    }
