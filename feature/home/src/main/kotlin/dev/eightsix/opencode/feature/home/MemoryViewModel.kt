package dev.eightsix.opencode.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.datastore.SecretStore
import dev.eightsix.opencode.core.datastore.ServerStore
import dev.eightsix.opencode.core.model.MemoryItem
import dev.eightsix.opencode.core.model.MemorySkill
import dev.eightsix.opencode.core.model.MemoryTag
import dev.eightsix.opencode.core.network.MemoryApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

enum class MemoryTab { Memories, Profile, Skills, Stats, Settings }

data class MemoryState(
    val tab: MemoryTab = MemoryTab.Memories,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val connected: Boolean = false,
    val error: String? = null,
    val query: String = "",
    val selectedTag: String? = null,
    val tags: List<MemoryTag> = emptyList(),
    val memories: List<MemoryItem> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val totalPages: Int = 1,
    val stats: JsonObject? = null,
    val profile: JsonObject? = null,
    val skills: List<MemorySkill> = emptyList(),
    val markdown: JsonObject? = null,
    val baseUrl: String = "",
    val username: String = "",
    val hasSecret: Boolean = false,
)

/** Optional opencode-mem integration: talks to the plugin's local web API at its configured URL. */
@HiltViewModel(assistedFactory = MemoryViewModel.Factory::class)
class MemoryViewModel
    @AssistedInject
    constructor(
        @Assisted private val serverId: String,
        private val manager: ConnectionManager,
        private val servers: ServerStore,
        private val secrets: SecretStore,
        private val http: OkHttpClient,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(serverId: String): MemoryViewModel
        }

        private val _state = MutableStateFlow(MemoryState())
        val state: StateFlow<MemoryState> = _state.asStateFlow()

        private var api: MemoryApi? = null

        init {
            viewModelScope.launch {
                val conn = manager.connection(serverId)
                val prefs = servers.state.first().prefs[serverId]
                val stored = prefs?.memoryBaseUrl
                val default = defaultBaseUrl(conn?.activeUrl ?: conn?.profile?.baseUrls?.firstOrNull())
                val base = stored?.takeIf { it.isNotBlank() } ?: default
                _state.update {
                    it.copy(
                        baseUrl = base,
                        username = prefs?.memoryUsername.orEmpty(),
                        hasSecret = !secrets.get(secretKey()).isNullOrEmpty(),
                    )
                }
                buildApi(base, prefs?.memoryUsername.orEmpty())
                refresh()
            }
        }

        private fun secretKey() = "memory/$serverId/secret"

        private fun defaultBaseUrl(serverUrl: String?): String {
            val url = serverUrl?.toHttpUrlOrNull() ?: return DEFAULT_URL
            val host = url.host
            val scheme = url.scheme.ifEmpty { "http" }
            return "$scheme://$host:4747"
        }

        private fun buildApi(
            baseUrl: String,
            username: String,
        ) {
            api =
                MemoryApi(
                    http = http,
                    baseUrl = { _state.value.baseUrl.ifBlank { baseUrl } },
                    username = { _state.value.username.ifBlank { username } },
                    secret = { secrets.get(secretKey()) },
                )
        }

        fun selectTab(tab: MemoryTab) {
            _state.update { it.copy(tab = tab) }
        }

        fun refresh() {
            val client = api ?: return
            viewModelScope.launch {
                _state.update { it.copy(loading = true, error = null) }
                val health = runCatching { client.health() }
                if (health.isFailure) {
                    _state.update {
                        it.copy(
                            loading = false,
                            busy = false,
                            connected = false,
                            error = health.exceptionOrNull()?.message ?: "Unreachable",
                        )
                    }
                    return@launch
                }
                _state.update { it.copy(connected = true) }
                loadData(client)
            }
        }

        private suspend fun loadData(client: MemoryApi) {
            _state.update { it.copy(loading = true, error = null) }
            coroutineScope {
                val tags = async { runCatching { client.tags() }.getOrDefault(emptyList()) }
                val page = async { runCatching { fetchPage(client, _state.value.query, _state.value.selectedTag, 1) } }
                val stats = async { runCatching { client.stats() }.getOrNull() }
                val profile = async { runCatching { client.profile() }.getOrNull() }
                val skills = async { runCatching { client.skills() }.getOrDefault(emptyList()) }
                val markdown = async { runCatching { client.markdownStatus() }.getOrNull() }
                val tagList = tags.await()
                val result = page.await()
                _state.update {
                    it.copy(
                        loading = false,
                        tags = tagList,
                        memories = result.getOrNull()?.items ?: it.memories,
                        total = result.getOrNull()?.total ?: it.total,
                        page = result.getOrNull()?.page ?: it.page,
                        totalPages = result.getOrNull()?.totalPages ?: it.totalPages,
                        stats = stats.await() ?: it.stats,
                        profile = profile.await() ?: it.profile,
                        skills = skills.await(),
                        markdown = markdown.await(),
                        error = result.exceptionOrNull()?.message,
                    )
                }
            }
        }

        private suspend fun fetchPage(
            client: MemoryApi,
            query: String,
            tag: String?,
            page: Int,
        ) = if (query.isBlank()) {
            client.memories(tag = tag, page = page)
        } else {
            client.search(query = query, tag = tag, page = page)
        }

        fun setQuery(value: String) {
            _state.update { it.copy(query = value) }
        }

        fun submitSearch() {
            val client = api ?: return
            viewModelScope.launch { loadData(client) }
        }

        fun selectTag(tag: String?) {
            _state.update { it.copy(selectedTag = tag) }
            submitSearch()
        }

        fun loadMore() {
            val client = api ?: return
            val current = _state.value
            if (current.loading || current.page >= current.totalPages) return
            viewModelScope.launch {
                _state.update { it.copy(busy = true) }
                val next = current.page + 1
                runCatching { fetchPage(client, current.query, current.selectedTag, next) }
                    .onSuccess { p ->
                        _state.update {
                            it.copy(
                                busy = false,
                                memories = (it.memories + p.items).distinctBy { m -> m.id },
                                page = p.page,
                                totalPages = p.totalPages,
                                total = p.total,
                            )
                        }
                    }.onFailure { e -> _state.update { it.copy(busy = false, error = e.message) } }
            }
        }

        fun addMemory(
            content: String,
            tag: String,
            type: String?,
            tags: List<String>,
            displayName: String?,
        ) {
            val client = api ?: return
            viewModelScope.launch {
                _state.update { it.copy(busy = true, error = null) }
                runCatching { client.addMemory(content, tag, type, tags, displayName) }
                    .onSuccess { loadData(client) }
                    .onFailure { e -> _state.update { it.copy(busy = false, error = e.message) } }
            }
        }

        fun updateMemory(
            id: String,
            content: String,
            type: String?,
            tags: List<String>,
        ) {
            val client = api ?: return
            viewModelScope.launch {
                _state.update { it.copy(busy = true, error = null) }
                runCatching { client.updateMemory(id, content, type, tags) }
                    .onSuccess { loadData(client) }
                    .onFailure { e -> _state.update { it.copy(busy = false, error = e.message) } }
            }
        }

        fun deleteMemory(id: String) {
            val client = api ?: return
            viewModelScope.launch {
                runCatching { client.deleteMemory(id) }
                    .onSuccess { loadData(client) }
                    .onFailure { e -> _state.update { it.copy(error = e.message) } }
            }
        }

        fun setPinned(
            item: MemoryItem,
            pinned: Boolean,
        ) {
            val client = api ?: return
            viewModelScope.launch {
                runCatching { client.pinMemory(item.id, pinned) }
                    .onSuccess { loadData(client) }
                    .onFailure { e -> _state.update { it.copy(error = e.message) } }
            }
        }

        fun saveSkill(
            original: MemorySkill?,
            id: String,
            name: String,
            description: String?,
            content: String,
            autoinvoke: Boolean,
            enabled: Boolean,
            containerTag: String?,
        ) {
            val client = api ?: return
            viewModelScope.launch {
                _state.update { it.copy(busy = true, error = null) }
                val result =
                    runCatching {
                        if (original == null) {
                            client.createSkill(id, name, description, content, autoinvoke, enabled, containerTag)
                        } else {
                            client.updateSkill(original.id, name, description, content, autoinvoke, enabled, containerTag)
                        }
                    }
                result
                    .onSuccess { loadData(client) }
                    .onFailure { e -> _state.update { it.copy(busy = false, error = e.message) } }
            }
        }

        fun deleteSkill(id: String) {
            val client = api ?: return
            viewModelScope.launch {
                runCatching { client.deleteSkill(id) }
                    .onSuccess { loadData(client) }
                    .onFailure { e -> _state.update { it.copy(error = e.message) } }
            }
        }

        fun saveConnection(
            baseUrl: String,
            username: String,
            secret: String?,
        ) {
            viewModelScope.launch {
                val url = baseUrl.trim().trimEnd('/')
                servers.updatePrefs(serverId) { it.copy(memoryBaseUrl = url, memoryUsername = username.trim()) }
                if (secret != null && secret.isNotEmpty()) {
                    secrets.put(secretKey(), secret)
                }
                _state.update {
                    it.copy(
                        baseUrl = url,
                        username = username.trim(),
                        hasSecret = !secrets.get(secretKey()).isNullOrEmpty(),
                        error = null,
                    )
                }
                buildApi(url, username.trim())
                refresh()
            }
        }

        fun forgetSecret() {
            secrets.remove(secretKey())
            _state.update { it.copy(hasSecret = false) }
            buildApi(_state.value.baseUrl, _state.value.username)
            refresh()
        }

        private companion object {
            const val DEFAULT_URL = "http://127.0.0.1:4747"
        }
    }
