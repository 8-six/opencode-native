package dev.eightsix.opencode.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.model.IntegrationInfo
import dev.eightsix.opencode.core.model.PluginInfo
import dev.eightsix.opencode.core.model.ProviderInfo
import dev.eightsix.opencode.core.model.SavedPermission
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Read-only server configuration (08 §9–§11). A section that fails to load stays empty and sets [failed]. */
data class ServerSettingsState(
    val loading: Boolean = true,
    val providers: List<ProviderInfo> = emptyList(),
    val integrations: List<IntegrationInfo> = emptyList(),
    val plugins: List<PluginInfo> = emptyList(),
    val saved: List<SavedPermission> = emptyList(),
    val failed: Boolean = false,
)

@HiltViewModel(assistedFactory = ServerSettingsViewModel.Factory::class)
class ServerSettingsViewModel
    @AssistedInject
    constructor(
        @Assisted private val serverId: String,
        private val manager: ConnectionManager,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(serverId: String): ServerSettingsViewModel
        }

        private val _state = MutableStateFlow(ServerSettingsState())
        val state: StateFlow<ServerSettingsState> = _state.asStateFlow()

        init {
            refresh()
        }

        fun refresh() {
            viewModelScope.launch {
                val api = manager.connection(serverId)?.api
                if (api == null) {
                    _state.value = ServerSettingsState(loading = false, failed = true)
                    return@launch
                }
                _state.update { it.copy(loading = true, failed = false) }
                coroutineScope {
                    val providers = async { runCatching { api.providerList() } }
                    val integrations = async { runCatching { api.integrationList() } }
                    val plugins = async { runCatching { api.pluginList() } }
                    val saved = async { runCatching { api.savedPermissionList() } }
                    val results = listOf(providers.await(), integrations.await(), plugins.await(), saved.await())
                    _state.value =
                        ServerSettingsState(
                            loading = false,
                            providers = providers.await().getOrDefault(emptyList()),
                            integrations = integrations.await().getOrDefault(emptyList()),
                            plugins = plugins.await().getOrDefault(emptyList()),
                            saved = saved.await().getOrDefault(emptyList()),
                            failed = results.any { it.isFailure },
                        )
                }
            }
        }

        fun removeSaved(id: String) {
            val api = manager.connections.value[serverId]?.api ?: return
            viewModelScope.launch {
                if (runCatching { api.savedPermissionRemove(id) }.isSuccess) {
                    _state.update { s -> s.copy(saved = s.saved.filterNot { it.id == id }) }
                }
            }
        }
    }
