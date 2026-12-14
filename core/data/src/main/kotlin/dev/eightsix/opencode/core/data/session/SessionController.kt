package dev.eightsix.opencode.core.data.session

import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.OcLog
import dev.eightsix.opencode.core.common.OcResult
import dev.eightsix.opencode.core.common.ocResult
import dev.eightsix.opencode.core.data.connection.ServerConnection
import dev.eightsix.opencode.core.network.PromptBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * Owns the transcript of one open session (06): initial load, live SSE reduction, resync after
 * reconnects, and the user actions (send, stop, permission reply). Cancel [scope] to stop it.
 */
class SessionController(
    private val connection: ServerConnection,
    val sessionId: String,
    private val scope: CoroutineScope,
    private val cache: dev.eightsix.opencode.core.datastore.cache.JsonCache,
) {
    private val _state = MutableStateFlow(TranscriptState())
    val state: StateFlow<TranscriptState> = _state.asStateFlow()
    private val _goal = MutableStateFlow<SessionGoal?>(null)
    val goal: StateFlow<SessionGoal?> = _goal.asStateFlow()
    private val goalRevision = AtomicLong()

    private var jobs = emptyList<Job>()

    /** True once a network load succeeded; a cache seed alone doesn't count. */
    private var networkLoaded = false

    fun start() {
        if (jobs.isNotEmpty()) return
        jobs =
            listOf(
                scope.launch { connection.resyncs.collect { load() } },
                scope.launch { connection.resyncs.collect { refreshGoal() } },
                scope.launch {
                    state.mapNotNull { it.session?.location?.directory }.distinctUntilChanged().collect { refreshGoal() }
                },
                scope.launch {
                    connection.events.collect { event ->
                        val (matches, goal) = goalEvent(event, sessionId)
                        if (matches) {
                            goalRevision.incrementAndGet()
                            _goal.value = goal
                        }
                    }
                },
                scope.launch {
                    connection.events.filter { it.sessionId == sessionId }.collect { event ->
                        val reduced = TranscriptReducer.reduce(_state.value, event)
                        _state.value = reduced.state
                        when (reduced.followup) {
                            Followup.RefetchMessages -> refetchMessages()
                            Followup.RefetchSession -> refetchSession()
                            else -> Unit
                        }
                    }
                },
                scope.launch { seedFromCache() },
                scope.launch {
                    _state
                        .map { it.messages }
                        .distinctUntilChanged()
                        .debounce(CACHE_DEBOUNCE_MS)
                        .collect { if (it.isNotEmpty()) cache.putMessages(connection.profile.id, sessionId, it.takeLast(CACHE_MESSAGES)) }
                },
                scope.launch { load() },
            )
    }

    /** Shows the cached transcript at once; the network load that follows replaces it. */
    private suspend fun seedFromCache() {
        val cached = cache.messages(connection.profile.id, sessionId)
        val cachedSession = cache.sessions(connection.profile.id).firstOrNull { it.id == sessionId }
        if (cached.isEmpty() && cachedSession == null) return
        // A failed network load marks the state loaded first when offline; the cache must still fill an empty transcript.
        _state.update {
            it.copy(
                loaded = true,
                session = it.session ?: cachedSession,
                messages = if (it.messages.isNotEmpty()) it.messages else cached,
            )
        }
    }

    fun stop() {
        jobs.forEach(Job::cancel)
        jobs = emptyList()
    }

    private suspend fun refreshGoal() {
        val directory =
            state.value.session
                ?.location
                ?.directory ?: return
        val revision = goalRevision.incrementAndGet()
        try {
            val result = connection.api.rpcCall("opencode.goal", "get", directory, buildJsonObject { put("sessionID", sessionId) })
            if (goalRevision.get() == revision) _goal.value = goalSnapshot(result)
        } catch (_: AppError) {
            // Optional RPC: leave the last known state unchanged when unavailable.
        } catch (_: java.io.IOException) {
            // The next reconnect will retry.
        }
    }

    suspend fun goalCommand(action: String): OcResult<Unit> =
        ocResult {
            connection.api.sessionCommand(sessionId, "goal", action)
            refreshGoal()
        }

    suspend fun load() {
        val api = connection.api
        try {
            val session = api.sessionGet(sessionId)
            val page = api.sessionMessageList(sessionId, limit = PAGE)
            val inbox = runCatching { api.sessionInboxList(sessionId) }.getOrDefault(emptyList())
            val permissions = runCatching { api.sessionPermissionList(sessionId) }.getOrDefault(emptyList())
            val forms = runCatching { api.sessionFormList(sessionId) }.getOrDefault(emptyList())
            val busy = connection.live.statuses.value[sessionId] ?: _state.value.status
            val wasLoaded = networkLoaded
            OcLog.i(TAG, "session loaded: " + page.data.size + " messages")
            networkLoaded = true
            _state.update { current ->
                current.copy(
                    loaded = true,
                    session = session,
                    messages = current.messages.mergeAuthoritative(page.data),
                    olderCursor = if (wasLoaded) current.olderCursor else page.cursor.next,
                    inbox = inbox,
                    permissions = permissions,
                    forms = forms,
                    status = busy,
                    error = null,
                )
            }
        } catch (e: AppError) {
            OcLog.w(TAG, "session load failed: " + e.javaClass.simpleName)
            _state.update { it.copy(loaded = true, error = e) }
        } catch (e: java.io.IOException) {
            _state.update { it.copy(loaded = true, error = AppError.Network(e)) }
        }
    }

    private suspend fun refetchMessages() {
        runCatching { connection.api.sessionMessageList(sessionId, limit = PAGE) }
            .onSuccess { page -> _state.update { it.copy(messages = it.messages.mergeAuthoritative(page.data)) } }
            .onFailure { OcLog.w(TAG, "refetch messages failed") }
    }

    private suspend fun refetchSession() {
        runCatching { connection.api.sessionGet(sessionId) }.onSuccess { s -> _state.update { it.copy(session = s) } }
    }

    suspend fun loadOlder() {
        val cursor = _state.value.olderCursor ?: return
        if (_state.value.loadingOlder) return
        _state.update { it.copy(loadingOlder = true) }
        try {
            val page = connection.api.sessionMessageList(sessionId, limit = PAGE, cursor = cursor)
            _state.update {
                it.copy(messages = it.messages.mergeAuthoritative(page.data), olderCursor = page.cursor.next, loadingOlder = false)
            }
        } catch (e: Exception) {
            _state.update { it.copy(loadingOlder = false) }
        }
    }

    /** Sends a prompt. While busy, [delivery] picks steer or queue. A fresh id makes retries idempotent. */
    suspend fun send(
        text: String,
        delivery: String?,
        files: List<dev.eightsix.opencode.core.network.PromptFileInput> = emptyList(),
    ): OcResult<Unit> =
        ocResult {
            val busy = _state.value.isBusy
            val slash = SlashCommands.parse(text)
            if (slash != null && commands().any { it.name == slash.first }) {
                connection.api.sessionCommand(sessionId, slash.first, slash.second, if (busy) delivery else null)
            } else {
                connection.api
                    .sessionPrompt(
                        sessionId,
                        PromptBody(text = text, files = files.ifEmpty { null }, delivery = if (busy) delivery else null),
                    )
            }
            Unit
        }

    private var commandCache: List<dev.eightsix.opencode.core.model.CommandInfo>? = null

    suspend fun commands(): List<dev.eightsix.opencode.core.model.CommandInfo> =
        commandCache ?: connection.api.commandList(directory).also { commandCache = it }

    suspend fun contextUsage(): OcResult<kotlinx.serialization.json.JsonElement> =
        ocResult { connection.api.experimentalSessionContextUsage(sessionId) }

    suspend fun locationMcpServers(): OcResult<List<dev.eightsix.opencode.core.model.McpServer>> {
        val location = directory ?: return OcResult.Failure(AppError.Unavailable)
        return ocResult { connection.api.mcpList(location) }
    }

    suspend fun rename(title: String): OcResult<Unit> =
        ocResult {
            connection.api.sessionUpdate(sessionId, title = title.trim())
            _state.update { s -> s.copy(session = s.session?.copy(title = title.trim())) }
        }

    suspend fun interrupt(): OcResult<Unit> =
        ocResult {
            connection.api.sessionInterrupt(sessionId)
            Unit
        }

    suspend fun replyPermission(
        requestId: String,
        decision: String,
    ): OcResult<Unit> =
        ocResult {
            connection.api.sessionPermissionReply(sessionId, requestId, decision)
            _state.update { s -> s.copy(permissions = s.permissions.filterNot { it.id == requestId }) }
        }

    suspend fun replyForm(
        formId: String,
        answer: kotlinx.serialization.json.JsonObject,
    ): OcResult<Unit> =
        ocResult {
            connection.api.sessionFormReply(sessionId, formId, answer)
            _state.update { s -> s.copy(forms = s.forms.filterNot { it.id == formId }) }
        }

    suspend fun dismissForm(formId: String): OcResult<Unit> =
        ocResult {
            connection.api.sessionFormCancel(sessionId, formId)
            _state.update { s -> s.copy(forms = s.forms.filterNot { it.id == formId }) }
        }

    private val directory: String? get() =
        _state.value.session
            ?.location
            ?.directory
            ?.takeIf { it.isNotEmpty() }

    suspend fun agents(): OcResult<List<dev.eightsix.opencode.core.model.AgentInfo>> =
        ocResult { connection.api.agentList(directory).filter { !it.hidden && it.isPrimary } }

    suspend fun models(): OcResult<List<dev.eightsix.opencode.core.model.ModelInfo>> =
        ocResult { connection.api.modelList(directory).filter { it.enabled } }

    suspend fun switchAgent(id: String): OcResult<Unit> =
        ocResult {
            connection.api.sessionSwitchAgent(sessionId, id)
            _state.update { s -> s.copy(session = s.session?.copy(agent = id)) }
        }

    suspend fun switchModel(ref: dev.eightsix.opencode.core.model.ModelRef): OcResult<Unit> =
        ocResult {
            connection.api.sessionSwitchModel(sessionId, ref)
            _state.update { s -> s.copy(session = s.session?.copy(model = ref)) }
        }

    suspend fun compact(): OcResult<Unit> = ocResult { connection.api.sessionCompact(sessionId) }

    suspend fun archive(): OcResult<Unit> =
        ocResult {
            connection.api.sessionUpdate(sessionId, archived = true)
            connection.live.removeSession(sessionId)
        }

    suspend fun delete(): OcResult<Unit> =
        ocResult {
            connection.api.sessionRemove(sessionId)
            connection.live.removeSession(sessionId)
        }

    suspend fun findFiles(query: String): List<dev.eightsix.opencode.core.model.FsEntry> {
        val dir = directory ?: return emptyList()
        return (ocResult { connection.api.fsFind(dir, query, "file", 8) } as? OcResult.Success)?.value.orEmpty()
    }

    suspend fun listDir(path: String?): OcResult<List<dev.eightsix.opencode.core.model.FsEntry>> =
        ocResult { connection.api.fsList(directory.orEmpty(), path).sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) }

    /** First 64 KiB of a file as text. */
    suspend fun readFile(path: String): OcResult<String> =
        ocResult { String(connection.api.fsRead(directory.orEmpty(), path, "bytes=0-65535"), Charsets.UTF_8) }

    suspend fun revertTo(messageId: String): OcResult<Unit> =
        ocResult {
            val revert = connection.api.sessionRevertStage(sessionId, messageId)
            _state.update { s -> s.copy(session = s.session?.copy(revert = revert)) }
        }

    suspend fun revertClear(): OcResult<Unit> =
        ocResult {
            connection.api.sessionRevertClear(sessionId)
            _state.update { s -> s.copy(session = s.session?.copy(revert = null)) }
        }

    suspend fun revertCommit(): OcResult<Unit> =
        ocResult {
            connection.api.sessionRevertCommit(sessionId)
            _state.update { s -> s.copy(session = s.session?.copy(revert = null)) }
        }

    suspend fun diff(): OcResult<List<dev.eightsix.opencode.core.model.FileDiff>> = ocResult { connection.api.sessionDiff(sessionId) }

    suspend fun fork(before: String? = null): OcResult<dev.eightsix.opencode.core.model.SessionInfo> =
        ocResult { connection.api.sessionFork(sessionId, before).also { connection.live.putSession(it) } }

    suspend fun cancelInbox(inboxId: String): OcResult<Unit> = ocResult { connection.api.sessionInboxCancel(sessionId, inboxId) }

    private companion object {
        const val TAG = "SessionController"
        const val PAGE = 50
        const val CACHE_DEBOUNCE_MS = 2_000L
        const val CACHE_MESSAGES = 100

        @Suppress("unused")
        val unused = UUID::class
    }
}
