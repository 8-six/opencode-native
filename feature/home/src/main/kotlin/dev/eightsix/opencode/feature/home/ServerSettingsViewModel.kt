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
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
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

/** Live facts about the server: latency samples, identity, usage totals and the editable config keys. */
data class Overview(
    val name: String = "",
    val url: String = "",
    val info: dev.eightsix.opencode.core.model.ServerInfo? = null,
    /** Round-trip time of the last samples in ms; null where the request failed. Oldest first. */
    val latency: List<Int?> = emptyList(),
    val stats: UsageStats? = null,
    val config: kotlinx.serialization.json.JsonObject? = null,
    val shells: List<ShellOption> = emptyList(),
)

/** One registered shell from `GET /api/config/shell`: executable path, display name and acceptability. */
data class ShellOption(
    val path: String,
    val name: String? = null,
    val acceptable: Boolean? = null,
)

/** Parses the shell list; plain strings are paths, objects keep path, optional name and acceptable. */
internal fun parseShells(response: JsonElement): List<ShellOption> {
    val list =
        (response as? kotlinx.serialization.json.JsonArray)
            ?: ((response as? kotlinx.serialization.json.JsonObject)?.get("data") as? kotlinx.serialization.json.JsonArray)
            ?: return emptyList()
    return list.mapNotNull {
        when (it) {
            is kotlinx.serialization.json.JsonPrimitive -> {
                it.contentOrNull?.takeIf { s -> s.isNotBlank() }?.let { path -> ShellOption(path = path) }
            }

            is kotlinx.serialization.json.JsonObject -> {
                val path = it["path"]?.jsonPrimitive?.contentOrNull?.takeIf { s -> s.isNotBlank() } ?: return@mapNotNull null
                ShellOption(
                    path = path,
                    name = it["name"]?.jsonPrimitive?.contentOrNull?.takeIf { s -> s.isNotBlank() },
                    acceptable = it["acceptable"]?.jsonPrimitive?.booleanOrNull,
                )
            }

            else -> {
                null
            }
        }
    }
}

data class UsageStats(
    val sessions: Int,
    val prompts: Int,
    val steps: Int,
    val cost: Double,
    val activity: List<Int>,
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

        private val _overview = MutableStateFlow(Overview())
        val overview: StateFlow<Overview> = _overview.asStateFlow()

        init {
            refresh()
            poll()
        }

        /** Pings the server every few seconds; the samples draw the pulse graph. */
        private fun poll() {
            viewModelScope.launch {
                val conn = manager.connection(serverId) ?: return@launch
                _overview.update { it.copy(name = conn.profile.name, url = conn.activeUrl) }
                while (true) {
                    val start = System.nanoTime()
                    val info = runCatching { conn.api.serverInfo() }.getOrNull()
                    val ms = info?.let { ((System.nanoTime() - start) / NANOS_PER_MS).toInt() }
                    _overview.update { o ->
                        o.copy(info = info ?: o.info, url = conn.activeUrl, latency = (o.latency + ms).takeLast(SAMPLES))
                    }
                    delay(POLL_PING_MS)
                }
            }
        }

        private suspend fun loadExtras() {
            val api = manager.connection(serverId)?.api ?: return
            val stats = runCatching { api.experimentalSessionStats(tools = "none") }.getOrNull()?.let(::parseStats)
            val config = runCatching { api.configGet() }.getOrNull()?.let(::parseConfig)
            val shells = runCatching { api.configShells() }.getOrNull()?.let(::parseShells).orEmpty()
            _overview.update { it.copy(stats = stats, config = config ?: it.config, shells = shells) }
        }

        fun setShell(path: String?) =
            patchConfig(
                buildJsonObject {
                    put("shell", if (path == null) kotlinx.serialization.json.JsonNull else kotlinx.serialization.json.JsonPrimitive(path))
                },
            )

        fun setExperimental(
            key: String,
            on: Boolean,
        ) = patchConfig(buildJsonObject { put("experimental", buildJsonObject { put(key, on) }) })

        private fun patchConfig(body: kotlinx.serialization.json.JsonObject) {
            val api = manager.connections.value[serverId]?.api ?: return
            viewModelScope.launch {
                runCatching { api.experimentalConfigUpdate(body) }.onFailure(::fail)
                loadExtras()
            }
        }

        fun refresh() {
            viewModelScope.launch {
                val api = manager.connection(serverId)?.api
                if (api == null) {
                    _state.value = ServerSettingsState(loading = false, failed = true)
                    return@launch
                }
                _state.update { it.copy(loading = true, failed = false) }
                launch { loadExtras() }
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

        private fun parseStats(response: JsonElement): UsageStats? {
            val d =
                (response as? kotlinx.serialization.json.JsonObject)?.let { (it["data"] as? kotlinx.serialization.json.JsonObject) ?: it }
                    ?: return null

            fun num(k: String) = (d[k] as? kotlinx.serialization.json.JsonPrimitive)?.doubleOrNull ?: 0.0
            val activity =
                (d["activity"] as? kotlinx.serialization.json.JsonArray).orEmpty().map {
                    ((it as? kotlinx.serialization.json.JsonObject)?.get("steps") as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull
                        ?: 0
                }
            return UsageStats(num("sessions").toInt(), num("prompts").toInt(), num("steps").toInt(), num("cost"), activity)
        }

        /** The config answer is a list of documents; the newest document's info wins key by key. */
        private fun parseConfig(response: JsonElement): kotlinx.serialization.json.JsonObject? {
            val list =
                (response as? kotlinx.serialization.json.JsonArray)
                    ?: ((response as? kotlinx.serialization.json.JsonObject)?.get("data") as? kotlinx.serialization.json.JsonArray)
                    ?: return null
            val merged = mutableMapOf<String, JsonElement>()
            list.forEach { entry ->
                ((entry as? kotlinx.serialization.json.JsonObject)?.get("info") as? kotlinx.serialization.json.JsonObject)?.let {
                    merged += it
                }
            }
            return kotlinx.serialization.json.JsonObject(merged)
        }

        private companion object {
            const val POLL_MS = 2_000L
            const val POLL_PING_MS = 3_000L
            const val SAMPLES = 40
            const val NANOS_PER_MS = 1_000_000L
        }
    }
