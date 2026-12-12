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
import dev.eightsix.opencode.core.data.session.SessionController
import dev.eightsix.opencode.core.data.session.TranscriptState
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.model.AppPrefs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowserState(
    val path: String? = null,
    val entries: List<dev.eightsix.opencode.core.model.FsEntry> = emptyList(),
    val previewName: String? = null,
    val preview: String? = null,
)

data class PickerItem(
    val id: String,
    val title: String,
    val subtitle: String?,
    val model: dev.eightsix.opencode.core.model.ModelRef?,
)

data class Picker(
    val items: List<PickerItem>,
    val isModels: Boolean,
)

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

        init {
            viewModelScope.launch {
                val conn = manager.connection(serverId) ?: return@launch
                conn.start()
                controller.value = SessionController(conn, sessionId, viewModelScope, cache).also { it.start() }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val state: StateFlow<TranscriptState> =
            controller
                .flatMapLatest { it?.state ?: flowOf(TranscriptState()) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TranscriptState())

        fun send(
            text: String,
            files: List<dev.eightsix.opencode.core.network.PromptFileInput> = emptyList(),
        ) {
            val c = controller.value ?: return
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

        val picker = MutableStateFlow<Picker?>(null)
        val modelNames = MutableStateFlow<Map<String, String>>(emptyMap())
        val agentNames = MutableStateFlow<Map<String, String>>(emptyMap())
        val defaultAgent = MutableStateFlow<String?>(null)

        /** Display names for the composer chips; the session only stores ids. */
        fun loadLabels() {
            val c = controller.value ?: return
            viewModelScope.launch {
                (c.models() as? OcResult.Success)?.value?.let { list -> modelNames.value = list.associate { it.id to it.name } }
                (c.agents() as? OcResult.Success)?.value?.let { list ->
                    agentNames.value = list.associate { it.id to it.name }
                    defaultAgent.value = list.firstOrNull { !it.hidden && !it.isSubagent }?.name
                }
            }
        }

        fun openAgents() =
            openPicker { c ->
                c.agents().let { r -> (r as? OcResult.Success)?.value?.map { PickerItem(it.id, it.name, it.description, null) } to r }
            }

        fun openModels() =
            openPicker { c ->
                c.models().let { r ->
                    (r as? OcResult.Success)?.value?.map { PickerItem(it.providerID + "/" + it.id, it.name, it.providerID, it.ref) } to r
                }
            }

        private fun openPicker(load: suspend (SessionController) -> Pair<List<PickerItem>?, OcResult<*>>) {
            val c = controller.value ?: return
            viewModelScope.launch {
                val (items, result) = load(c)
                if (items != null) picker.value = Picker(items, isModels = items.firstOrNull()?.model != null) else report(result.asUnit())
            }
        }

        private fun OcResult<*>.asUnit(): OcResult<Unit> = if (this is OcResult.Failure) this else OcResult.Success(Unit)

        fun choose(item: PickerItem) {
            val c = controller.value ?: return
            val isModels = picker.value?.isModels == true
            picker.value = null
            viewModelScope.launch {
                report(if (isModels) c.switchModel(item.model!!) else c.switchAgent(item.id))
            }
        }

        fun closePicker() {
            picker.value = null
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
        val diff = MutableStateFlow<List<dev.eightsix.opencode.core.model.FileDiff>?>(null)

        fun searchFiles(query: String) {
            val c = controller.value ?: return
            viewModelScope.launch { files.value = c.findFiles(query) }
        }

        fun clearFiles() {
            files.value = emptyList()
        }

        fun loadDiff() {
            val c = controller.value ?: return
            viewModelScope.launch {
                when (val r = c.diff()) {
                    is OcResult.Success -> diff.value = r.value
                    is OcResult.Failure -> report(OcResult.Failure(r.error))
                }
            }
        }

        fun closeDiff() {
            diff.value = null
        }

        fun fork(onOpen: (String) -> Unit) {
            val c = controller.value ?: return
            viewModelScope.launch {
                when (val r = c.fork()) {
                    is OcResult.Success -> onOpen(r.value.id)
                    is OcResult.Failure -> report(OcResult.Failure(r.error))
                }
            }
        }

        val browser = MutableStateFlow<BrowserState?>(null)

        fun openBrowser(path: String? = null) {
            val c = controller.value ?: return
            viewModelScope.launch {
                when (val r = c.listDir(path)) {
                    is OcResult.Success -> browser.value = BrowserState(path, r.value)
                    is OcResult.Failure -> actionError.value = r.error
                }
            }
        }

        fun openEntry(entry: dev.eightsix.opencode.core.model.FsEntry) {
            val c = controller.value ?: return
            if (entry.isDirectory) return openBrowser(entry.path)
            viewModelScope.launch {
                when (val r = c.readFile(entry.path)) {
                    is OcResult.Success -> browser.update { it?.copy(previewName = entry.name, preview = r.value) }
                    is OcResult.Failure -> actionError.value = r.error
                }
            }
        }

        fun browserUp() {
            val cur = browser.value ?: return
            if (cur.preview != null) {
                browser.value = cur.copy(previewName = null, preview = null)
            } else {
                val parent =
                    cur.path
                        ?.trimEnd('/')
                        ?.substringBeforeLast('/', "")
                        ?.takeIf { it.isNotEmpty() }
                if (cur.path == null) browser.value = null else openBrowser(parent)
            }
        }

        fun closeBrowser() {
            browser.value = null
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

        override fun onCleared() {
            controller.value?.stop()
        }
    }
