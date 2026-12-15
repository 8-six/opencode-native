package dev.eightsix.opencode.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.OcResult
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.session.FreshSessions
import dev.eightsix.opencode.core.data.session.SessionController
import dev.eightsix.opencode.core.data.session.TranscriptState
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.model.AppPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = SessionViewModel.Factory::class)
class SessionViewModel
    @AssistedInject
    constructor(
        @Assisted("server") private val serverId: String,
        @Assisted("session") private val sessionId: String,
        private val manager: ConnectionManager,
        private val prefsStore: AppPrefsStore,
        private val cache: dev.eightsix.opencode.core.datastore.cache.JsonCache,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                @Assisted("server") serverId: String,
                @Assisted("session") sessionId: String,
            ): SessionViewModel
        }

        private val controller = MutableStateFlow<SessionController?>(null)
        val actionError = MutableStateFlow<AppError?>(null)

        /** Draft attachments live here so they survive rotation. */
        val attachments = MutableStateFlow<List<dev.eightsix.opencode.core.network.PromptFileInput>>(emptyList())

        fun setAttachments(list: List<dev.eightsix.opencode.core.network.PromptFileInput>) {
            attachments.value = list
        }

        /** Running background jobs of this session and its sub-agents; polled while the screen lives (experimental API). */
        val jobs = MutableStateFlow<List<JobRow>>(emptyList())

        val prefs: StateFlow<AppPrefs> = prefsStore.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, AppPrefs())

        @OptIn(ExperimentalCoroutinesApi::class)
        val goal =
            controller
                .flatMapLatest { it?.goal ?: flowOf(null) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun goalCommand(action: String) {
            if (action !in setOf("pause", "resume", "clear")) return
            val c = controller.value ?: return
            viewModelScope.launch { report(c.goalCommand(action)) }
        }

        init {
            viewModelScope.launch {
                val conn = manager.connection(serverId) ?: return@launch
                conn.start()
                controller.value = SessionController(conn, sessionId, viewModelScope, cache).also { it.start() }
                while (true) {
                    val list = runCatching { parseJobs(conn.api.experimentalJobList(sessionID = sessionId, descendants = "true")) }
                    jobs.value = list.getOrDefault(emptyList()).filter { it.running }
                    delay(JOB_POLL_MS)
                }
            }
        }

        val context = MutableStateFlow(ContextState())
        private var contextJob: Job? = null

        fun openContext() {
            contextJob?.cancel()
            context.value = ContextState(open = true)
            val c = controller.value
            if (c == null) {
                context.value = ContextState(open = true, failed = true, mcpFailed = true)
                return
            }
            contextJob =
                viewModelScope.launch {
                    launch {
                        val result = c.contextUsage()
                        val usage = (result as? OcResult.Success)?.value?.let(::parseContextUsage)
                        context.update { it.copy(usage = usage, failed = usage == null) }
                    }
                    launch {
                        when (val result = c.locationMcpServers()) {
                            is OcResult.Success -> context.update { it.copy(mcpServers = result.value) }
                            is OcResult.Failure -> context.update { it.copy(mcpFailed = true) }
                        }
                    }
                }
        }

        fun closeContext() {
            contextJob?.cancel()
            context.value = ContextState()
        }

        fun cancelJob(job: JobRow) {
            val conn = manager.connections.value[serverId] ?: return
            viewModelScope.launch {
                runCatching { conn.api.experimentalJobCancel(job.id) }
                jobs.value = jobs.value.filter { it.id != job.id }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val state: StateFlow<TranscriptState> =
            controller
                .flatMapLatest { it?.state ?: flowOf(TranscriptState()) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TranscriptState())

        /** Fetches image bytes for a tool result from the server session's location. */
        suspend fun readToolMedia(media: ToolMedia): ByteArray {
            val api = manager.connections.value[serverId]?.api ?: manager.connection(serverId)?.api ?: error("Not connected")
            return fetchToolMedia(
                api,
                state.value.session
                    ?.location
                    ?.directory,
                media,
            )
        }

        /** Reads up to 64 KiB of a text file for a tool preview; null for binary, outside-base or unreadable files. */
        suspend fun readToolFile(path: String): String? {
            val api = manager.connections.value[serverId]?.api ?: manager.connection(serverId)?.api ?: return null
            val directory =
                state.value.session
                    ?.location
                    ?.directory ?: return null
            val relative = toolFileRelativePath(directory, path) ?: return null
            val bytes =
                try {
                    api.fsRead(directory, relative, range = "bytes=0-65535")
                } catch (c: kotlinx.coroutines.CancellationException) {
                    throw c
                } catch (_: Exception) {
                    return null
                }
            if (bytes.any { it == 0.toByte() }) return null
            return bytes.decodeToString()
        }

        /** Reads one page of shell output from [cursor] for a running ShellMessage. */
        suspend fun readShellOutput(
            shellId: String,
            cursor: Long,
        ): dev.eightsix.opencode.core.model.ShellOutput? {
            val api = manager.connections.value[serverId]?.api ?: manager.connection(serverId)?.api ?: return null
            val directory =
                state.value.session
                    ?.location
                    ?.directory ?: return null
            return try {
                api.shellOutput(directory, shellId, cursor)
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (_: Exception) {
                null
            }
        }

        fun send(
            text: String,
            files: List<dev.eightsix.opencode.core.network.PromptFileInput> = emptyList(),
        ) {
            val c = controller.value ?: return
            FreshSessions.take(sessionId)
            viewModelScope.launch {
                val prefs: AppPrefs = prefsStore.prefs.first()
                report(c.send(text.trim(), prefs.busyDelivery.wire, files))
            }
        }

        fun stop() {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.interrupt()) }
        }

        fun reply(
            requestId: String,
            decision: String,
        ) {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.replyPermission(requestId, decision)) }
        }

        fun replyForm(
            formId: String,
            answer: kotlinx.serialization.json.JsonObject,
        ) {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.replyForm(formId, answer)) }
        }

        fun dismissForm(formId: String) {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.dismissForm(formId)) }
        }

        val sheet = MutableStateFlow<ModelSheetData?>(null)
        val modelNames = MutableStateFlow<Map<String, String>>(emptyMap())

        /** Context window size by "provider/model". */
        val modelLimits = MutableStateFlow<Map<String, Long>>(emptyMap())
        val agentNames = MutableStateFlow<Map<String, String>>(emptyMap())
        val defaultAgent = MutableStateFlow<String?>(null)

        /** Display names for the composer chips; the session only stores ids. */
        fun loadLabels() {
            val c = controller.value ?: return
            viewModelScope.launch {
                (c.models() as? OcResult.Success)?.value?.let { list ->
                    modelNames.value = list.associate { it.id to it.name }
                    modelLimits.value = list.associate { it.providerID + "/" + it.id to it.limit.context }
                }
                (c.agents() as? OcResult.Success)?.value?.let { list ->
                    agentNames.value = list.associate { it.id to it.name }
                    defaultAgent.value = list.firstOrNull { !it.hidden && !it.isSubagent }?.name
                }
            }
        }

        fun openSheet() {
            val c = controller.value ?: return
            viewModelScope.launch {
                val models = c.models()
                if (models is OcResult.Success) {
                    sheet.value = ModelSheetData(models.value, (c.agents() as? OcResult.Success)?.value.orEmpty())
                } else {
                    report(models.asUnit())
                }
            }
        }

        private fun OcResult<*>.asUnit(): OcResult<Unit> = if (this is OcResult.Failure) this else OcResult.Success(Unit)

        fun chooseModel(ref: dev.eightsix.opencode.core.model.ModelRef) {
            val c = controller.value ?: return
            sheet.value = null
            val key = "$serverId/${ref.providerID}/${ref.id}"
            val chosen = ref.copy(variant = prefs.value.modelVariants[key] ?: ref.variant)
            viewModelScope.launch { report(c.switchModel(chosen)) }
        }

        fun chooseEffort(
            ref: dev.eightsix.opencode.core.model.ModelRef,
            active: Boolean,
        ) {
            viewModelScope.launch {
                if (active) {
                    val c = controller.value ?: return@launch
                    val result = c.switchModel(ref)
                    report(result)
                    if (result is OcResult.Failure) return@launch
                }
                val key = "$serverId/${ref.providerID}/${ref.id}"
                val variant = ref.variant
                prefsStore.update {
                    it.copy(modelVariants = if (variant == null) it.modelVariants - key else it.modelVariants + (key to variant))
                }
            }
        }

        fun toggleFavoriteModel(key: String) {
            viewModelScope.launch {
                prefsStore.update {
                    it.copy(favoriteModels = if (key in it.favoriteModels) it.favoriteModels - key else it.favoriteModels + key)
                }
            }
        }

        fun setModelHidden(
            key: String,
            hidden: Boolean,
        ) {
            viewModelScope.launch {
                prefsStore.update { it.copy(hiddenModels = if (hidden) it.hiddenModels + key else it.hiddenModels - key) }
            }
        }

        fun chooseAgent(id: String) {
            val c = controller.value ?: return
            sheet.value = null
            viewModelScope.launch { report(c.switchAgent(id)) }
        }

        fun closeSheet() {
            sheet.value = null
        }

        fun rename(title: String) {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.rename(title)) }
        }

        val commands = MutableStateFlow<List<dev.eightsix.opencode.core.model.CommandInfo>>(emptyList())

        fun loadCommands() {
            val c = controller.value ?: return
            if (commands.value.isNotEmpty()) return
            viewModelScope.launch { runCatching { c.commands() }.onSuccess { commands.value = it } }
        }

        val files = MutableStateFlow<List<dev.eightsix.opencode.core.model.FsEntry>>(emptyList())

        fun searchFiles(query: String) {
            val c = controller.value ?: return
            viewModelScope.launch { files.value = c.findFiles(query) }
        }

        fun clearFiles() {
            files.value = emptyList()
        }

        private val _prefill = MutableStateFlow<String?>(null)

        /** Text to put in the composer once, after "Edit and resend". */
        val prefill: StateFlow<String?> = _prefill

        fun clearPrefill() {
            _prefill.value = null
        }

        /** Reverts to before [message] and puts its text back in the composer. */
        fun editMessage(message: dev.eightsix.opencode.core.model.UserMessage) {
            val c = controller.value ?: return
            viewModelScope.launch {
                val result = c.revertTo(message.id)
                report(result)
                if (result is OcResult.Success) _prefill.value = message.text
            }
        }

        /** Sends again the prompt just before the answer [answerId]. */
        fun retryAnswer(answerId: String) {
            val messages = state.value.messages
            val end = messages.indexOfFirst { it.id == answerId }.takeIf { it >= 0 } ?: return
            val prompt =
                messages
                    .subList(0, end)
                    .lastOrNull { it is dev.eightsix.opencode.core.model.UserMessage } as? dev.eightsix.opencode.core.model.UserMessage
            prompt?.text?.takeIf { it.isNotBlank() }?.let { send(it) }
        }

        /** Forks the session; [before] drops that message and every later one. */
        fun fork(
            before: String?,
            onOpen: (String) -> Unit,
        ) {
            val c = controller.value ?: return
            viewModelScope.launch {
                when (val r = c.fork(before)) {
                    is OcResult.Success -> onOpen(r.value.id)
                    is OcResult.Failure -> report(OcResult.Failure(r.error))
                }
            }
        }

        fun revertTo(messageId: String) {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.revertTo(messageId)) }
        }

        fun revertClear() {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.revertClear()) }
        }

        fun revertCommit() {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.revertCommit()) }
        }

        fun attachmentTooLarge() {
            actionError.value = AppError.Unavailable
        }

        fun compact() {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.compact()) }
        }

        fun archive(onDone: () -> Unit) {
            val c = controller.value ?: return
            viewModelScope.launch { if (c.archive() is OcResult.Success) onDone() else actionError.value = AppError.Unavailable }
        }

        fun delete(onDone: () -> Unit) {
            val c = controller.value ?: return
            viewModelScope.launch { if (c.delete() is OcResult.Success) onDone() else actionError.value = AppError.Unavailable }
        }

        fun cancelQueued(inboxId: String) {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.cancelInbox(inboxId)) }
        }

        fun loadOlder() {
            val c = controller.value ?: return
            viewModelScope.launch { c.loadOlder() }
        }

        fun retry() {
            val c = controller.value ?: return
            viewModelScope.launch { c.load() }
        }

        private fun report(result: OcResult<Unit>) {
            actionError.value = (result as? OcResult.Failure)?.error
        }

        fun dismissActionError() {
            actionError.value = null
        }

        private companion object {
            const val JOB_POLL_MS = 4_000L
        }

        override fun onCleared() {
            controller.value?.stop()
            val empty = state.value.loaded && state.value.messages.isEmpty()
            val conn = manager.connections.value[serverId]
            if (FreshSessions.take(sessionId) && empty && conn != null) {
                // viewModelScope is already cancelled here, so the cleanup runs on its own scope.
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    runCatching {
                        conn.api.sessionRemove(sessionId)
                        conn.live.removeSession(sessionId)
                    }
                }
            }
        }
    }

/** Maps a tool file path to the session-base relative path; absolute paths outside the base return null. */
internal fun toolFileRelativePath(
    directory: String,
    path: String,
): String? {
    val base = directory.trimEnd('/')
    return when {
        path.startsWith("$base/") -> path.removePrefix("$base/")
        path.startsWith("/") -> null
        else -> path.removePrefix("./")
    }
}
