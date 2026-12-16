@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package dev.eightsix.opencode.feature.session

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.model.FsEntry
import dev.eightsix.opencode.core.ui.LocalDrawerController
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcButtonGroup
import dev.eightsix.opencode.core.ui.OcButtonGroupOption
import dev.eightsix.opencode.core.ui.OcDrawerMenu
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcIconAction
import dev.eightsix.opencode.core.ui.OcSearchField
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.Syntax
import dev.eightsix.opencode.core.ui.groupedShape
import dev.eightsix.opencode.core.ui.rememberHighlightedAsync
import dev.eightsix.opencode.core.ui.userMessage
import kotlinx.coroutines.launch

/** Project file tree with a text preview (06 §10). */
@Composable
fun FilesScreen(
    serverId: String,
    directory: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialFile: String? = null,
    picker: Boolean = false,
    onOpenSession: (String) -> Unit = {},
    viewModel: FilesViewModel =
        hiltViewModel<FilesViewModel, FilesViewModel.Factory>(creationCallback = { it.create(serverId, directory) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val preview = state.preview
    val currentOpenSession by rememberUpdatedState(onOpenSession)
    val listState = rememberLazyListState()
    LaunchedEffect(initialFile) { initialFile?.let { viewModel.open(FsEntry(it)) } }
    LaunchedEffect(state.createdSessionId) {
        state.createdSessionId?.let { id ->
            viewModel.consumeCreatedSession()
            currentOpenSession(id)
        }
    }
    // A file opened from a link in the chat goes back to the chat, not to the tree.
    val closePreview = { if (initialFile != null && preview?.entry?.path == initialFile) onBack() else viewModel.closePreview() }
    BackHandler(enabled = preview != null) { closePreview() }
    dev.eightsix.opencode.core.ui.OcPageHost(
        preview,
        depth = { if (it == null) 0 else 1 },
        modifier = modifier,
        key = { it?.entry?.path },
    ) { shown ->
        if (shown != null) {
            PreviewPane(shown, onBack = closePreview, onRetry = { viewModel.open(shown.entry) })
        } else {
            val actions =
                TreeActions(viewModel::search, viewModel::refresh, viewModel::toggle, viewModel::open, viewModel::toggleChangedOnly)
            TreePane(state, actions, TreeUi(listState), onBack, picker = picker, onCreate = viewModel::createProject)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TreePane(
    state: FilesState,
    actions: TreeActions,
    ui: TreeUi,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    picker: Boolean = false,
    onCreate: (String) -> Unit = {},
) {
    val searching = state.query.isNotBlank()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val pickedPath = picked?.let { resolveProjectDirectory(state.directory, it) }
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            OcTopBar(
                scrollBehavior = scroll,
                title = {
                    Column {
                        Text(
                            if (picker) {
                                stringResource(R.string.session_new_project)
                            } else {
                                state.directory
                                    .trimEnd('/')
                                    .substringAfterLast('/')
                                    .ifEmpty { "/" }
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!picker) {
                            Text(
                                state.directory,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
                actions = {
                    LocalDrawerController.current?.let { OcDrawerMenu(it) }
                    dev.eightsix.opencode.core.ui
                        .RefreshButton(onClick = actions.refresh, description = stringResource(R.string.files_refresh), tonal = true)
                },
            )
        },
        bottomBar = {
            if (picker) {
                Surface(tonalElevation = 2.dp) {
                    Column(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (pickedPath == null) {
                            Text(
                                stringResource(R.string.files_picker_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    pickedPath.trimEnd('/').substringAfterLast('/').ifEmpty { "/" },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.MiddleEllipsis,
                                )
                                Text(
                                    pickedPath,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily =
                                        dev.eightsix.opencode.core.ui
                                            .ocMonoFamily(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.MiddleEllipsis,
                                )
                            }
                        }
                        state.createError?.let {
                            dev.eightsix.opencode.core.ui
                                .OcErrorCard(it.userMessage())
                        }
                        OcButton(
                            onClick = { picked?.let { onCreate(resolveProjectDirectory(state.directory, it)) } },
                            enabled = pickedPath != null && !state.creating,
                            modifier = Modifier.fillMaxWidth(),
                            variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Filled,
                        ) {
                            if (state.creating) {
                                LoadingIndicator(Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(stringResource(R.string.files_picker_use))
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().then(if (picker) Modifier else Modifier.navigationBarsPadding()),
            state = ui.listState,
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
        ) {
            if (!picker) {
                stickyHeader(key = "search") {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OcSearchField(
                                value = state.query,
                                onValueChange = actions.search,
                                placeholder = stringResource(R.string.files_search_hint),
                            )
                            GitSummary(state)
                            if (state.status.isNotEmpty()) {
                                OcButtonGroup(
                                    options =
                                        listOf(
                                            OcButtonGroupOption(false, stringResource(R.string.files_all)),
                                            OcButtonGroupOption(true, stringResource(R.string.files_changed, state.status.size)),
                                        ),
                                    selected = state.changedOnly,
                                    onSelect = { changed -> if (state.changedOnly != changed) actions.toggleChanged() },
                                )
                            }
                        }
                    }
                }
            }
            val results = state.results
            when {
                !picker && searching && state.query.isNotBlank() -> {
                    if (results != null && results.isEmpty()) {
                        item(key = "none") { Notice(stringResource(R.string.files_no_matches)) }
                    }
                    val found = results.orEmpty()
                    itemsIndexed(found, key = { _, e -> "r" + e.path }) { index, e ->
                        val st = state.status[e.path]?.let { changeStyle(it.status) }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = groupedShape(index, found.size),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 1.dp),
                        ) {
                            dev.eightsix.opencode.core.ui.OcRow(
                                e.name,
                                Modifier.clickable(role = Role.Button) { actions.open(e) },
                                supporting = e.path.takeIf { it != e.name },
                                leading = { OcIcon(fileIcon(e), null) },
                                titleMaxLines = 1,
                                titleColor = st?.color ?: Color.Unspecified,
                            )
                        }
                    }
                }

                !picker && state.changedOnly -> {
                    changedItems(state)
                }

                else -> {
                    treeItems(state, actions, picker, picked) { picked = it.path }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.treeItems(
    state: FilesState,
    actions: TreeActions,
    picker: Boolean = false,
    picked: String? = null,
    onPick: (FsEntry) -> Unit = {},
) {
    if (ROOT in state.loading && state.children[ROOT] == null) {
        item(key = "loading") { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() } }
        return
    }
    state.error?.let { err ->
        item(key = "error") {
            dev.eightsix.opencode.core.ui.OcErrorCard(
                err.userMessage(),
                Modifier.padding(16.dp),
                actions = { OcButton(onClick = actions.refresh) { Text(stringResource(R.string.files_retry)) } },
            )
        }
    }
    if (state.children[ROOT]?.isEmpty() == true) item(key = "empty") { Notice(stringResource(R.string.files_empty_folder)) }
    val rows = mutableListOf<Pair<FsEntry?, Int>>()

    fun walk(
        dir: String,
        depth: Int,
    ) {
        val list = state.children[dir].orEmpty().let { entries -> if (picker) entries.filter { it.isDirectory } else entries }
        if (dir != ROOT && state.children[dir]?.isEmpty() == true) rows += null to depth
        list.forEach { e ->
            rows += e to depth
            if (e.isDirectory && e.path in state.expanded) walk(e.path, depth + 1)
        }
    }
    walk(ROOT, 0)
    val directoryStatuses = if (picker) emptyMap() else directoryStatuses(state.status.mapValues { it.value.status })
    val runIndex = IntArray(rows.size)
    val runSize = IntArray(rows.size) { 1 }
    var cursor = 0
    while (cursor < rows.size) {
        val entry = rows[cursor].first
        if (entry == null) {
            cursor++
            continue
        }
        val depth = rows[cursor].second
        val parent = entry.path.substringBeforeLast('/', "")
        var end = cursor + 1
        while (end < rows.size) {
            val nextEntry = rows[end].first
            if (nextEntry == null || rows[end].second != depth || nextEntry.path.substringBeforeLast('/', "") != parent) break
            end++
        }
        val count = end - cursor
        for (i in cursor until end) {
            runIndex[i] = i - cursor
            runSize[i] = count
        }
        cursor = end
    }
    items(rows.size, key = { rows[it].first?.path ?: ("empty" + it) }) { i ->
        val (entry, depth) = rows[i]
        if (entry == null) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp + INDENT * depth + 28.dp, top = 4.dp, bottom = 8.dp)) {
                Text(
                    stringResource(R.string.files_empty_folder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            TreeRow(
                entry,
                depth,
                expanded = entry.path in state.expanded,
                loading = entry.path in state.loading,
                status = if (picker) null else state.status[entry.path],
                directoryStatus = if (picker) null else statusForPath(entry.path, directoryStatuses).takeIf { entry.isDirectory },
                selected = picker && picked == entry.path,
                onClick = {
                    if (entry.isDirectory) {
                        if (picker) onPick(entry)
                        actions.toggle(entry)
                    } else {
                        actions.open(entry)
                    }
                },
                modifier = Modifier.animateItem(),
                shape = groupedShape(runIndex[i], runSize[i]),
            )
        }
    }
}

internal class TreeUi(
    val listState: LazyListState,
)

internal class TreeActions(
    val search: (String) -> Unit,
    val refresh: () -> Unit,
    val toggle: (FsEntry) -> Unit,
    val open: (FsEntry) -> Unit,
    val toggleChanged: () -> Unit,
)

private val INDENT = 16.dp
private val ROW_HEIGHT = 48.dp
private const val IGNORED_ALPHA = 0.5f

private val IGNORED_NAMES =
    setOf(".git", "build", "node_modules", "target", ".gradle", "dist", ".idea", ".next", "__pycache__", ".DS_Store")

/** The server has no ignore list, so the usual build and tool folders are dimmed by name. */
private fun isIgnoredName(name: String) = name in IGNORED_NAMES

private fun androidx.compose.foundation.lazy.LazyListScope.changedItems(state: FilesState) {
    val diffs = state.diffs
    if (diffs == null) {
        item(key = "loading") { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() } }
    } else if (diffs.isEmpty()) {
        item(key = "none") { Notice(stringResource(R.string.changes_empty)) }
    } else {
        changesItems(diffs)
    }
}

@Composable
internal fun TreeRow(
    entry: FsEntry,
    depth: Int,
    expanded: Boolean,
    loading: Boolean,
    status: dev.eightsix.opencode.core.model.VcsFileStatus?,
    directoryStatus: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    shape: Shape = MaterialTheme.shapes.large,
) {
    val change = status?.let { changeStyle(it.status) }
    val directoryChange = directoryStatus?.let { changeStyle(it) }
    val ignored = isIgnoredName(entry.name)
    val stateText = stringResource(if (expanded) R.string.files_expanded else R.string.files_collapsed)
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 1.dp),
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = ROW_HEIGHT)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { if (entry.isDirectory) stateDescription = stateText }
                .padding(start = 12.dp + INDENT * depth, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                if (loading) {
                    LoadingIndicator(Modifier.size(18.dp))
                } else {
                    CompositionLocalProvider(
                        LocalContentColor provides
                            (
                                change?.color ?: directoryChange?.color
                                    ?: if (entry.isDirectory) MaterialTheme.colorScheme.primary else LocalContentColor.current
                            ),
                    ) { OcIcon(fileIcon(entry, expanded), null, Modifier.size(20.dp)) }
                }
            }
            Text(
                entry.name,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                color =
                    when {
                        selected -> MaterialTheme.colorScheme.onSecondaryContainer
                        change != null -> change.color
                        directoryChange != null -> directoryChange.color
                        ignored -> MaterialTheme.colorScheme.onSurface.copy(alpha = IGNORED_ALPHA)
                        else -> Color.Unspecified
                    },
            )
            if (selected) OcIcon(OcIcons.Check, null, Modifier.size(18.dp))
            // A folder with changed files inside: a dot in the change colour, so it shows even when the name is ignored or selected.
            if (directoryChange != null && change == null) {
                Box(Modifier.size(8.dp).background(directoryChange.color, CircleShape).testTag("tree-row-dot"))
            }
            if (change != null) {
                if (status.additions + status.deletions > 0) {
                    Text(
                        "+${status.additions} -${status.deletions}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily =
                            dev.eightsix.opencode.core.ui
                                .ocMonoFamily(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(change.letter, style = MaterialTheme.typography.labelLarge, color = change.color)
            }
        }
    }
}

/** Branch, base and the size of the working-tree change, in one line. */
@Composable
private fun GitSummary(state: FilesState) {
    val branch = state.branch ?: return
    val adds = state.status.values.sumOf { it.additions }
    val dels = state.status.values.sumOf { it.deletions }
    Row(
        Modifier.fillMaxWidth().then(if (LocalReduceMotion.current) Modifier else Modifier.animateContentSize()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OcIcon(OcIcons.ForkRight, null, Modifier.size(18.dp))
        Text(
            branch,
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelLarge,
            fontFamily =
                dev.eightsix.opencode.core.ui
                    .ocMonoFamily(),
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
        state.base?.takeIf { it != branch }?.let {
            Text("← $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        if (state.status.isEmpty()) {
            Text(
                stringResource(R.string.files_clean),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "${state.status.size}",
                style = MaterialTheme.typography.labelMedium,
                fontFamily =
                    dev.eightsix.opencode.core.ui
                        .ocMonoFamily(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "+$adds",
                style = MaterialTheme.typography.labelMedium,
                fontFamily =
                    dev.eightsix.opencode.core.ui
                        .ocMonoFamily(),
                color = changeStyle("added").color,
            )
            Text(
                "-$dels",
                style = MaterialTheme.typography.labelMedium,
                fontFamily =
                    dev.eightsix.opencode.core.ui
                        .ocMonoFamily(),
                color = changeStyle("deleted").color,
            )
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val MARKDOWN_EXTENSIONS = setOf("md", "mdx", "markdown")
private val HTML_EXTENSIONS = setOf("html", "htm", "xhtml")
private val CSS_EXTENSIONS = setOf("css", "scss", "sass", "less")
private val JS_EXTENSIONS = setOf("js", "jsx", "mjs", "cjs", "ts", "tsx", "mts", "cts", "vue", "svelte")
private val PHP_EXTENSIONS = setOf("php", "phtml")
private val DATA_EXTENSIONS =
    setOf("json", "jsonc", "json5", "yaml", "yml", "toml", "xml", "plist", "ini", "cfg", "conf", "env")
private val CODE_EXTENSIONS =
    setOf(
        "kt",
        "kts",
        "java",
        "py",
        "rs",
        "go",
        "c",
        "cc",
        "cpp",
        "cxx",
        "h",
        "hpp",
        "cs",
        "swift",
        "m",
        "mm",
        "rb",
        "dart",
        "lua",
        "r",
        "scala",
        "groovy",
    )
private val SHELL_EXTENSIONS = setOf("sh", "bash", "zsh", "fish", "ps1", "bat", "cmd")
private val TABLE_EXTENSIONS = setOf("csv", "tsv", "xls", "xlsx", "ods")
private val DATABASE_EXTENSIONS = setOf("db", "sqlite", "sqlite3", "sql")
private val PDF_EXTENSIONS = setOf("pdf")
private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "ico", "avif", "heic", "tif", "tiff")
private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "flac", "m4a", "aac", "opus")
private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "webm", "avi", "m4v", "3gp")
private val ARCHIVE_EXTENSIONS = setOf("zip", "tar", "gz", "tgz", "bz2", "xz", "7z", "rar", "jar", "war")
private val DOCUMENT_EXTENSIONS = setOf("doc", "docx", "odt", "rtf", "pages")
private val TEXT_EXTENSIONS = setOf("txt", "log", "rst", "tex", "adoc")
private val CONFIG_NAMES =
    setOf("dockerfile", "makefile", "cmakelists.txt", "gradle.properties", ".gitignore", ".gitattributes", ".editorconfig")

/** Material Symbols icon chosen by file name and extension, following Android's file type conventions. */
internal fun fileIcon(
    entry: FsEntry,
    expanded: Boolean = false,
): Int {
    if (entry.isDirectory) return if (expanded) OcIcons.FolderOpen else OcIcons.Folder
    val name = entry.name.lowercase()
    if (name in CONFIG_NAMES || name.startsWith(".env")) return OcIcons.Settings
    if (name.endsWith(".lock")) return OcIcons.Lock
    val ext = name.substringAfterLast('.', "")
    return when (ext) {
        in MARKDOWN_EXTENSIONS -> OcIcons.Markdown
        in HTML_EXTENSIONS -> OcIcons.Html
        in CSS_EXTENSIONS -> OcIcons.Css
        in JS_EXTENSIONS -> OcIcons.Javascript
        in PHP_EXTENSIONS -> OcIcons.Php
        in DATA_EXTENSIONS -> OcIcons.DataObject
        in CODE_EXTENSIONS -> OcIcons.Code
        in SHELL_EXTENSIONS -> OcIcons.Terminal
        in TABLE_EXTENSIONS -> OcIcons.TableChart
        in DATABASE_EXTENSIONS -> OcIcons.Database
        in PDF_EXTENSIONS -> OcIcons.PictureAsPdf
        in IMAGE_EXTENSIONS -> OcIcons.Image
        in AUDIO_EXTENSIONS -> OcIcons.AudioFile
        in VIDEO_EXTENSIONS -> OcIcons.VideoFile
        in ARCHIVE_EXTENSIONS -> OcIcons.FolderZip
        in DOCUMENT_EXTENSIONS -> OcIcons.Docs
        in TEXT_EXTENSIONS -> OcIcons.TextSnippet
        else -> OcIcons.Description
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PreviewPane(
    preview: FilePreview,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val markdown =
        preview.entry.name
            .substringAfterLast('.', "")
            .lowercase() in setOf("md", "markdown", "mdx")
    var rendered by rememberSaveable(preview.entry.path) { mutableStateOf(true) }
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            OcTopBar(
                title = {
                    Column {
                        Text(preview.entry.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                        if (preview.entry.path != preview.entry.name) {
                            Text(
                                preview.entry.path,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
                actions = {
                    val text = preview.text
                    if (markdown && !text.isNullOrEmpty()) {
                        OcIconAction(
                            if (rendered) OcIcons.Code else OcIcons.Article,
                            stringResource(if (rendered) R.string.files_view_source else R.string.files_view_rendered),
                            onClick = { rendered = !rendered },
                        )
                    }
                    if (!text.isNullOrEmpty()) {
                        val label = preview.entry.name
                        OcIconAction(
                            OcIcons.ContentCopy,
                            stringResource(R.string.files_copy),
                            onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) } },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).navigationBarsPadding()) {
            val text = preview.text
            when {
                preview.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                }

                preview.error != null -> {
                    dev.eightsix.opencode.core.ui.OcErrorCard(
                        preview.error.userMessage(),
                        Modifier.padding(16.dp),
                        actions = { OcButton(onClick = onRetry) { Text(stringResource(R.string.files_retry)) } },
                    )
                }

                preview.binary -> {
                    dev.eightsix.opencode.core.ui.OcEmptyState(
                        icon = OcIcons.Description,
                        text = stringResource(R.string.files_binary),
                    )
                }

                text.isNullOrEmpty() -> {
                    dev.eightsix.opencode.core.ui.OcEmptyState(
                        icon = OcIcons.Description,
                        text = stringResource(R.string.files_empty_file),
                    )
                }

                else -> {
                    if (preview.truncated) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(R.string.files_truncated),
                                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    if (markdown && rendered) {
                        dev.eightsix.opencode.core.ui
                            .OcMarkdown(text, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp))
                    } else {
                        CodeView(text, preview.entry.name)
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeView(
    text: String,
    name: String,
) {
    dev.eightsix.opencode.core.ui.OcCodeBlock(
        text,
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        language =
            dev.eightsix.opencode.core.ui.Syntax
                .language(name),
        languageLabel = name,
        lineNumbers = true,
        container = MaterialTheme.colorScheme.surfaceContainerLow,
        fillHeight = true,
    )
}
