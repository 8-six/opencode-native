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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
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
import dev.eightsix.opencode.core.model.FsEntry
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.Syntax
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
    viewModel: FilesViewModel =
        hiltViewModel<FilesViewModel, FilesViewModel.Factory>(creationCallback = { it.create(serverId, directory) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val preview = state.preview
    val listState = rememberLazyListState()
    LaunchedEffect(initialFile) { initialFile?.let { viewModel.open(FsEntry(it)) } }
    // A file opened from a link in the chat goes back to the chat, not to the tree.
    val closePreview = { if (initialFile != null && preview?.entry?.path == initialFile) onBack() else viewModel.closePreview() }
    BackHandler(enabled = preview != null) { closePreview() }
    if (preview != null) {
        PreviewPane(preview, onBack = closePreview, onRetry = { viewModel.open(preview.entry) }, modifier = modifier)
    } else {
        val actions = TreeActions(viewModel::search, viewModel::refresh, viewModel::toggle, viewModel::open, viewModel::toggleChangedOnly)
        TreePane(state, actions, TreeUi(listState), onBack, modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TreePane(
    state: FilesState,
    actions: TreeActions,
    ui: TreeUi,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val searching = state.query.isNotBlank()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scroll,
                title = {
                    Column {
                        Text(state.directory.trimEnd('/').substringAfterLast('/'), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            state.directory,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
                actions = {
                    dev.eightsix.opencode.core.ui
                        .RefreshButton(onClick = actions.refresh, description = stringResource(R.string.files_refresh))
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = ui.listState,
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp),
        ) {
            stickyHeader(key = "search") {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = actions.search,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.files_search_hint)) },
                            leadingIcon = { OcIcon(OcIcons.Search, null) },
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(onClick = { actions.search("") }) {
                                        OcIcon(OcIcons.Close, stringResource(R.string.files_clear))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = CircleShape,
                        )
                        GitSummary(state)
                        if (state.status.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !state.changedOnly,
                                    onClick = { if (state.changedOnly) actions.toggleChanged() },
                                    label = { Text(stringResource(R.string.files_all)) },
                                )
                                FilterChip(
                                    selected = state.changedOnly,
                                    onClick = { if (!state.changedOnly) actions.toggleChanged() },
                                    label = { Text(stringResource(R.string.files_changed, state.status.size)) },
                                )
                            }
                        }
                    }
                }
            }
            val results = state.results
            when {
                searching && state.query.isNotBlank() -> {
                    if (results != null && results.isEmpty()) {
                        item(key = "none") { Notice(stringResource(R.string.files_no_matches)) }
                    }
                    items(results.orEmpty(), key = { "r" + it.path }) { e ->
                        val st = state.status[e.path]?.let { changeStyle(it.status) }
                        ListItem(
                            headlineContent = {
                                Text(e.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, color = st?.color ?: Color.Unspecified)
                            },
                            supportingContent =
                                e.path.takeIf { it != e.name }?.let { p ->
                                    { Text(p, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) }
                                },
                            leadingContent = { OcIcon(fileIcon(e), null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable(role = Role.Button) { actions.open(e) },
                        )
                    }
                }

                state.changedOnly -> {
                    changedItems(state)
                }

                else -> {
                    treeItems(state, actions)
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.treeItems(
    state: FilesState,
    actions: TreeActions,
) {
    if (ROOT in state.loading && state.children[ROOT] == null) {
        item(key = "loading") { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() } }
        return
    }
    state.error?.let { err ->
        item(key = "error") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(err.userMessage(), color = MaterialTheme.colorScheme.error)
                Button(onClick = actions.refresh) { Text(stringResource(R.string.files_retry)) }
            }
        }
    }
    if (state.children[ROOT]?.isEmpty() == true) item(key = "empty") { Notice(stringResource(R.string.files_empty_folder)) }
    val rows = mutableListOf<Pair<FsEntry?, Int>>()

    fun walk(
        dir: String,
        depth: Int,
    ) {
        val list = state.children[dir].orEmpty()
        if (dir != ROOT && state.children[dir]?.isEmpty() == true) rows += null to depth
        list.forEach { e ->
            rows += e to depth
            if (e.isDirectory && e.path in state.expanded) walk(e.path, depth + 1)
        }
    }
    walk(ROOT, 0)
    val dirtyDirs =
        state.status.keys
            .flatMap { p -> p.split('/').dropLast(1).runningReduce { acc, s -> "$acc/$s" } }
            .toSet()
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
                status = state.status[entry.path],
                dirty = entry.isDirectory && dirtyDirs.contains(entry.path),
                onClick = { if (entry.isDirectory) actions.toggle(entry) else actions.open(entry) },
                modifier = Modifier.animateItem(),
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
private val ROW_HEIGHT = 36.dp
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
private fun TreeRow(
    entry: FsEntry,
    depth: Int,
    expanded: Boolean,
    loading: Boolean,
    status: dev.eightsix.opencode.core.model.VcsFileStatus?,
    dirty: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val change = status?.let { changeStyle(it.status) }
    val dirtyColor = changeStyle("modified").color
    val ignored = isIgnoredName(entry.name)
    val stateText = stringResource(if (expanded) R.string.files_expanded else R.string.files_collapsed)
    Row(
        modifier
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
                    LocalContentColor provides if (entry.isDirectory) MaterialTheme.colorScheme.primary else LocalContentColor.current,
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
                    change != null -> change.color
                    dirty -> dirtyColor
                    ignored -> MaterialTheme.colorScheme.onSurface.copy(alpha = IGNORED_ALPHA)
                    else -> Color.Unspecified
                },
        )
        if (change != null) {
            if (status.additions + status.deletions > 0) {
                Text(
                    "+${status.additions} -${status.deletions}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(change.letter, style = MaterialTheme.typography.labelLarge, color = change.color)
        } else if (dirty) {
            Box(Modifier.size(6.dp).background(dirtyColor, CircleShape))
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
        Modifier.fillMaxWidth().animateContentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OcIcon(OcIcons.ForkRight, null, Modifier.size(18.dp))
        Text(
            branch,
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelLarge,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
        state.base?.let {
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
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "+$adds",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = changeStyle("added").color,
            )
            Text(
                "-$dels",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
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

private val CODE_EXTENSIONS =
    setOf(
        "kt",
        "kts",
        "java",
        "js",
        "jsx",
        "ts",
        "tsx",
        "py",
        "rs",
        "go",
        "c",
        "cc",
        "cpp",
        "h",
        "hpp",
        "sh",
        "json",
        "xml",
        "yml",
        "yaml",
        "toml",
        "html",
        "css",
    )
private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "ico")

private fun fileIcon(
    entry: FsEntry,
    expanded: Boolean = false,
): Int =
    when {
        entry.isDirectory -> if (expanded) OcIcons.FolderOpen else OcIcons.Folder
        entry.name.substringAfterLast('.', "").lowercase() in CODE_EXTENSIONS -> OcIcons.Code
        entry.name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS -> OcIcons.Image
        else -> OcIcons.Description
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PreviewPane(
    preview: FilePreview,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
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
                    if (!text.isNullOrEmpty()) {
                        val label = preview.entry.name
                        IconButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) } }) {
                            OcIcon(OcIcons.ContentCopy, stringResource(R.string.files_copy))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val text = preview.text
            when {
                preview.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                }

                preview.error != null -> {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(preview.error.userMessage(), color = MaterialTheme.colorScheme.error)
                        Button(onClick = onRetry) { Text(stringResource(R.string.files_retry)) }
                    }
                }

                preview.binary -> {
                    Notice(stringResource(R.string.files_binary))
                }

                text.isNullOrEmpty() -> {
                    Notice(stringResource(R.string.files_empty_file))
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
                    CodeView(text, preview.entry.name)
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
    val highlighted by rememberHighlightedAsync(text.removeSuffix("\n"), Syntax.language(name))
    val lines = text.removeSuffix("\n").lines()
    val style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, lineHeight = CODE_LINE_HEIGHT)
    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow).verticalScroll(rememberScrollState())) {
        Text(
            (1..lines.size).joinToString("\n"),
            Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Text(
            highlighted,
            Modifier.horizontalScroll(rememberScrollState()).padding(end = 16.dp, top = 12.dp, bottom = 12.dp),
            style = style,
            softWrap = false,
        )
    }
}

private val CODE_LINE_HEIGHT =
    androidx.compose.ui.unit
        .TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp)
