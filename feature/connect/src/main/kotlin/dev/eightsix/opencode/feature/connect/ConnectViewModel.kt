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

@HiltViewModel
class ConnectViewModel
    @Inject
    constructor(
        private val repository: ServerRepository,
    ) : ViewModel() {
        val servers: StateFlow<ServersState?> =
            repository.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
