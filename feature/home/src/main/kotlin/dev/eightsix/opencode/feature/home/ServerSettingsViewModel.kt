package dev.eightsix.opencode.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.model.IntegrationInfo
import dev.eightsix.opencode.core.model.IntegrationMethod
import dev.eightsix.opencode.core.model.PluginInfo
import dev.eightsix.opencode.core.model.ProviderInfo
import dev.eightsix.opencode.core.model.SavedPermission
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Read-only server configuration (08 §9–§11). A section that fails to load stays empty and sets [failed]. */
data class ServerSettingsState(
    val loading: Boolean = true,
    val providers: List<ProviderInfo> = emptyList(),
    val integrations: List<IntegrationInfo> = emptyList(),
    val plugins: List<PluginInfo> = emptyList(),
    val saved: List<SavedPermission> = emptyList(),
    val failed: Boolean = false,
    val attempt: ConnectAttempt? = null,
    val connectError: AppError? = null,
)

/** An integration sign-in in progress: OAuth (open [url], maybe paste a code) or a server-side command. */
data class ConnectAttempt(
    val integrationId: String,
    val attemptId: String,
    val kind: String,
    val url: String? = null,
    val instructions: String? = null,
    val needsCode: Boolean = false,
    val status: String = "pending",
    val message: String? = null,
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

        fun connectKey(
            integrationId: String,
            key: String,
        ) {
            val api = manager.connections.value[serverId]?.api ?: return
            viewModelScope.launch {
                runCatching { api.integrationConnectKey(integrationId, buildJsonObject { put("key", key) }) }
                    .onSuccess { refresh() }
                    .onFailure { fail(it) }
            }
        }

        fun connectMethod(
            integrationId: String,
            method: IntegrationMethod,
        ) {
            val api = manager.connections.value[serverId]?.api ?: return
            val methodId = method.id ?: return
            val body = buildJsonObject { put("methodID", methodId) }
            viewModelScope.launch {
                runCatching {
                    when (method.type) {
                        "oauth" -> {
                            startAttempt(integrationId, "oauth", api.integrationOauthConnect(integrationId, body))
                        }

                        "command" -> {
                            startAttempt(integrationId, "command", api.integrationCommandConnect(integrationId, body))
                        }

                        else -> {
                            api.integrationConnectExternal(integrationId, body)
                            refresh()
                        }
                    }
                }.onFailure { fail(it) }
            }
        }

        fun completeOauth(code: String?) {
            val a = _state.value.attempt ?: return
            val api = manager.connections.value[serverId]?.api ?: return
            viewModelScope.launch {
                runCatching {
                    api.integrationOauthComplete(a.integrationId, a.attemptId, buildJsonObject { code?.let { put("code", it) } })
                }.onSuccess {
                    finish()
                }.onFailure { fail(it) }
            }
        }

        fun cancelAttempt() {
            val a = _state.value.attempt ?: return
            val api = manager.connections.value[serverId]?.api
            poll?.cancel()
            _state.update { it.copy(attempt = null) }
            if (api != null) {
                viewModelScope.launch {
                    runCatching {
                        if (a.kind == "oauth") {
                            api.integrationOauthCancel(a.integrationId, a.attemptId)
                        } else {
                            api.integrationCommandCancel(a.integrationId, a.attemptId)
                        }
                    }
                }
            }
        }

        fun dismissConnectError() = _state.update { it.copy(connectError = null) }

        private var poll: Job? = null

        private fun startAttempt(
            integrationId: String,
            kind: String,
            response: JsonElement,
        ) {
            val data = response.jsonObject["data"]?.jsonObject ?: return
            val attempt =
                ConnectAttempt(
                    integrationId = integrationId,
                    attemptId = data["attemptID"]?.jsonPrimitive?.content ?: return,
                    kind = kind,
                    url = data["url"]?.jsonPrimitive?.contentOrNull,
                    instructions = data["instructions"]?.jsonPrimitive?.contentOrNull,
                    needsCode = data["mode"]?.jsonPrimitive?.contentOrNull == "code",
                )
            _state.update { it.copy(attempt = attempt, connectError = null) }
            poll?.cancel()
            poll = viewModelScope.launch { watch(attempt) }
        }

        private suspend fun watch(attempt: ConnectAttempt) {
            val api = manager.connections.value[serverId]?.api ?: return
            while (true) {
                delay(POLL_MS)
                val data =
                    runCatching {
                        val r =
                            if (attempt.kind == "oauth") {
                                api.integrationOauthStatus(attempt.integrationId, attempt.attemptId)
                            } else {
                                api.integrationCommandStatus(attempt.integrationId, attempt.attemptId)
                            }
                        r.jsonObject["data"]?.jsonObject
                    }.getOrNull() ?: continue
                val status = data["status"]?.jsonPrimitive?.contentOrNull ?: continue
                val message = data["message"]?.jsonPrimitive?.contentOrNull
                _state.update { s -> s.copy(attempt = s.attempt?.copy(status = status, message = message)) }
                if (status == "complete") {
                    finish()
                    return
                }
                if (status != "pending") return
            }
        }

        private fun finish() {
            poll?.cancel()
            _state.update { it.copy(attempt = null) }
            refresh()
        }

        private fun fail(error: Throwable) {
            _state.update { it.copy(connectError = error as? AppError ?: AppError.Network(java.io.IOException(error.message))) }
        }

        fun renameCredential(
            id: String,
            label: String,
        ) = mutate { api -> api.credentialUpdate(id, buildJsonObject { put("label", label) }) }

        fun activateCredential(id: String) = mutate { api -> api.credentialActivate(id) }

        fun removeCredential(id: String) = mutate { api -> api.credentialRemove(id) }

        private fun mutate(block: suspend (dev.eightsix.opencode.core.network.OpenCodeApi) -> Unit) {
            val api = manager.connections.value[serverId]?.api ?: return
            viewModelScope.launch {
                runCatching { block(api) }.onFailure(::fail)
                refresh()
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

        private companion object {
            const val POLL_MS = 2_000L
        }
    }
