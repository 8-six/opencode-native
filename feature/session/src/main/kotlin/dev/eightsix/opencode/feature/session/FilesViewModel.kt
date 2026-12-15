package dev.eightsix.opencode.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.model.FsEntry
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Key of the project root in [FilesState.children]. */
internal const val ROOT = ""

/** Resolves a tree path relative to its base directory into a normalized absolute directory. */
internal fun resolveProjectDirectory(
    base: String,
    relative: String,
): String {
    val raw = if (relative.startsWith("/")) relative else "${base.trimEnd('/')}/$relative"
    val parts = ArrayDeque<String>()
    for (part in raw.split('/')) {
        when (part) {
            "", "." -> Unit
            ".." -> if (parts.isNotEmpty()) parts.removeLast()
            else -> parts.addLast(part)
        }
    }
    return "/" + parts.joinToString("/")
}

/** A directory inherits a common descendant status; mixed statuses use modified. */
internal fun directoryStatuses(files: Map<String, String>): Map<String, String> {
    val result = mutableMapOf<String, String>()
    for ((path, status) in files) {
        val parts =
            path
                .removePrefix("./")
                .split('/')
                .dropLast(1)
                .filter { it.isNotEmpty() }
        var directory = ""
        for (part in parts) {
            directory = if (directory.isEmpty()) part else "$directory/$part"
            val previous = result[directory]
            result[directory] = if (previous == null || previous == status) status else "modified"
        }
    }
    return result
}

/** Git status of a directory entry, tolerant of the trailing slash fs/list gives directories. */
internal fun statusForPath(
    path: String,
    statuses: Map<String, String>,
): String? = statuses[path.trimEnd('/')]

/** An open file: its first 64 KiB as text, or a reason there is no text. */
data class FilePreview(
    val entry: FsEntry,
    val text: String? = null,
    val truncated: Boolean = false,
    val binary: Boolean = false,
    val loading: Boolean = true,
    val error: AppError? = null,
)

/** Lazily loaded project tree plus the open file and the search results (06 §10). */
data class FilesState(
    val directory: String,
    val children: Map<String, List<FsEntry>> = emptyMap(),
    val expanded: Set<String> = emptySet(),
    val loading: Set<String> = setOf(ROOT),
    val error: AppError? = null,
    val preview: FilePreview? = null,
    val query: String = "",
    val results: List<FsEntry>? = null,
    /** Git status of each changed file, keyed by its path relative to [directory]. */
    val status: Map<String, dev.eightsix.opencode.core.model.VcsFileStatus> = emptyMap(),
    val changedOnly: Boolean = false,
    val branch: String? = null,
    val base: String? = null,
    /** Patches of the working tree, for the Changed view. */
    val diffs: List<dev.eightsix.opencode.core.model.FileDiff>? = null,
    val creating: Boolean = false,
    val createError: AppError? = null,
    val createdSessionId: String? = null,
)

@HiltViewModel(assistedFactory = FilesViewModel.Factory::class)
class FilesViewModel
    @AssistedInject
    constructor(
        @Assisted("serverId") private val serverId: String,
        @Assisted("directory") private val directory: String,
        private val manager: ConnectionManager,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                @Assisted("serverId") serverId: String,
                @Assisted("directory") directory: String,
            ): FilesViewModel
        }

        private val _state = MutableStateFlow(FilesState(directory))
        val state: StateFlow<FilesState> = _state.asStateFlow()
        private var searchJob: Job? = null

        init {
            load(ROOT)
            loadStatus()
            observeChanges()
        }

        /** Refresh git status and diffs after filesystem, step or branch changes, debounced (07 §2.2). */
        private fun observeChanges() {
            viewModelScope.launch {
                val conn = manager.connection(serverId) ?: return@launch
                filesRefreshEvents(conn.events, directory).collect { loadStatus() }
            }
        }

        private fun loadStatus() {
            viewModelScope.launch {
                val list = runCatching { api().vcsStatus(directory) }.getOrDefault(emptyList())
                _state.update { it.copy(status = list.associateBy { s -> s.file }) }
                val vcs = runCatching { api().vcsGet(directory) }.getOrNull()
                val base = runCatching { api().vcsBase(directory) }.getOrNull()
                _state.update { it.copy(branch = vcs?.branch?.current, base = base?.name) }
                val diffs = runCatching { api().vcsDiff(directory, "working") }.getOrNull()
                _state.update { it.copy(diffs = diffs) }
            }
        }

        fun toggleChangedOnly() = _state.update { it.copy(changedOnly = !it.changedOnly) }

        private suspend fun api() = manager.connections.value[serverId]?.api ?: manager.connection(serverId)?.api ?: error("Not connected")

        private fun Throwable.asAppError(): AppError = this as? AppError ?: AppError.Network(java.io.IOException(message))

        fun load(dir: String) {
            viewModelScope.launch {
                _state.update { it.copy(loading = it.loading + dir, error = null) }
                val result =
                    runCatching {
                        api().fsList(directory, dir.ifEmpty { null }).sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                    }
                _state.update { s ->
                    result.fold(
                        { list -> s.copy(children = s.children + (dir to list), loading = s.loading - dir) },
                        { e -> s.copy(loading = s.loading - dir, error = e.asAppError(), expanded = s.expanded - dir) },
                    )
                }
            }
        }

        /** Reloads in place: the old rows stay until the new ones arrive, so the list keeps its scroll position. */
        fun refresh() {
            load(ROOT)
            _state.value.expanded.forEach(::load)
            loadStatus()
        }

        fun toggle(entry: FsEntry) {
            val open = entry.path in _state.value.expanded
            _state.update { it.copy(expanded = if (open) it.expanded - entry.path else it.expanded + entry.path) }
            if (!open && entry.path !in _state.value.children) load(entry.path)
        }

        fun open(entry: FsEntry) {
            _state.update { it.copy(preview = FilePreview(entry)) }
            viewModelScope.launch {
                val result =
                    runCatching { api().fsRead(directory, entry.path, "bytes=0-$PREVIEW_BYTES") }
                        .recoverCatching { if ((it as? AppError.Server)?.status == RANGE_NOT_SATISFIABLE) ByteArray(0) else throw it }
                _state.update { s ->
                    if (s.preview?.entry?.path != entry.path) return@update s
                    s.copy(
                        preview =
                            result.fold(
                                { bytes ->
                                    val binary = bytes.any { it == 0.toByte() }
                                    FilePreview(
                                        entry,
                                        text = if (binary) null else String(bytes, 0, minOf(bytes.size, PREVIEW_BYTES), Charsets.UTF_8),
                                        truncated = bytes.size > PREVIEW_BYTES,
                                        binary = binary,
                                        loading = false,
                                    )
                                },
                                { e -> FilePreview(entry, loading = false, error = e.asAppError()) },
                            ),
                    )
                }
            }
        }

        fun closePreview() = _state.update { it.copy(preview = null) }

        /** Creates a session in the picked absolute directory and exposes its id once ready. */
        fun createProject(directory: String) {
            if (_state.value.creating) return
            _state.update { it.copy(creating = true, createError = null) }
            viewModelScope.launch {
                runCatching { api().sessionCreate(directory) }.fold(
                    onSuccess = { created ->
                        val conn = manager.connections.value[serverId] ?: manager.connection(serverId)
                        conn?.live?.putSession(created)
                        dev.eightsix.opencode.core.data.session.FreshSessions
                            .add(created.id)
                        _state.update { it.copy(creating = false, createdSessionId = created.id) }
                    },
                    onFailure = { e ->
                        _state.update { it.copy(creating = false, createError = e.asAppError()) }
                    },
                )
            }
        }

        fun consumeCreatedSession() = _state.update { it.copy(createdSessionId = null) }

        fun search(query: String) {
            _state.update { it.copy(query = query, results = if (query.isBlank()) null else it.results) }
            searchJob?.cancel()
            if (query.isBlank()) return
            searchJob =
                viewModelScope.launch {
                    delay(SEARCH_DEBOUNCE_MS)
                    val found = runCatching { api().fsFind(directory, query.trim(), "file", SEARCH_LIMIT) }.getOrDefault(emptyList())
                    // The server matches fuzzily; keep only paths that contain the query.
                    val exact = found.filter { it.path.contains(query.trim(), ignoreCase = true) }
                    _state.update { it.copy(results = exact) }
                }
        }

        private companion object {
            /** Preview size; one extra byte is requested to tell a file of exactly this size from a longer one. */
            const val PREVIEW_BYTES = 65_536
            const val RANGE_NOT_SATISFIABLE = 416
            const val SEARCH_DEBOUNCE_MS = 250L
            const val SEARCH_LIMIT = 50
        }
    }

/** Events that change the file list or git status for [directory], flattened into one debounced refresh. */
@OptIn(FlowPreview::class)
internal fun filesRefreshEvents(
    events: Flow<dev.eightsix.opencode.core.model.ServerEvent>,
    directory: String,
): Flow<Unit> =
    events
        .filter {
            it.type == "filesystem.changed" ||
                it.type == "session.step.ended" ||
                it.type == "vcs.branch.updated"
        }.filter { it.directory == null || it.directory == directory }
        .debounce(REFRESH_DEBOUNCE_MS)
        .map { Unit }

internal const val REFRESH_DEBOUNCE_MS = 800L
