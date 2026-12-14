package dev.eightsix.opencode.feature.home

import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.data.connection.ConnectionState
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.groupedShape
import dev.eightsix.opencode.core.ui.relativeTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    serverId: String,
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenServerSettings: () -> Unit,
    onOpenFiles: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel<HomeViewModel, HomeViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsState()
    var picking by remember { mutableStateOf<ProjectPick?>(null) }
    var folderPicker by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HomeFilter.All) }
    var project by rememberSaveable { mutableStateOf<String?>(null) }
    val rows =
        remember(state.rows, query, filter, project) {
            val byFilter =
                when (filter) {
                    HomeFilter.All -> state.rows
                    HomeFilter.Running -> state.rows.filter { it.busy }
                    HomeFilter.NeedsInput -> state.rows.filter { it.needsInput }
                }.filter {
                    project == null || it.session.location.directory
                        .trimEnd('/') == project
                }
            if (query.isBlank()) {
                byFilter
            } else {
                byFilter.filter { r ->
                    (r.session.title.orEmpty() + " " + r.session.location.directory).contains(query.trim(), ignoreCase = true)
                }
            }
        }
    val withSessions =
        remember(state.projects, state.rows) {
            val used =
                state.rows
                    .map {
                        it.session.location.directory
                            .trimEnd('/')
                    }.toSet()
            state.projects.filter { it.canonical.trimEnd('/') in used }
        }
    val grouped =
        remember(rows) {
            rows.groupBy {
                it.session.location.directory
                    .trimEnd('/')
            }
        }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { ServerTitle(state.serverName, state.connection) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
                actions = {
                    val filesLabel = stringResource(R.string.home_browse_files)
                    IconButton(onClick = {
                        if (state.projects.size == 1) onOpenFiles(state.projects[0].canonical) else picking = ProjectPick.Files
                    }) { OcIcon(OcIcons.FolderOpen, filesLabel) }
                    val label = stringResource(R.string.server_settings_title)
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                        tooltip = { PlainTooltip { Text(label) } },
                        state = rememberTooltipState(),
                    ) {
                        IconButton(onClick = onOpenServerSettings) { OcIcon(OcIcons.Tune, label) }
                    }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { picking = ProjectPick.NewSession },
                icon = { OcIcon(OcIcons.Add, null) },
                text = { Text(stringResource(R.string.home_new_session)) },
            )
        },
    ) { padding ->
        if (state.rows.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    modifier = Modifier.size(144.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.Chat, null, Modifier.size(56.dp)) }
                }
                Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.headlineSmallEmphasized)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 96.dp)) {
                if (withSessions.size >= 2) {
                    item(key = "projects") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(withSessions, key = { it.canonical }) { p ->
                                val dir = p.canonical.trimEnd('/')
                                val count =
                                    state.rows.count {
                                        it.session.location.directory
                                            .trimEnd('/') == dir
                                    }
                                val busy =
                                    state.rows.any {
                                        it.busy && it.session.location.directory
                                            .trimEnd('/') == dir
                                    }
                                ProjectCard(p.displayName, p.canonical, count, busy, project == dir) {
                                    project = if (project == dir) null else dir
                                }
                            }
                        }
                    }
                }
                if (state.rows.size >= 8) {
                    item {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(stringResource(R.string.home_search)) },
                            leadingIcon = { OcIcon(OcIcons.Search, null) },
                            singleLine = true,
                            shape = CircleShape,
                            colors =
                                TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                ),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
                if (filter != HomeFilter.All || state.rows.any { it.busy || it.needsInput }) {
                    item {
                        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { filter = f },
                                    label = { Text(stringResource(f.label)) },
                                    leadingIcon = if (filter == f) ({ OcIcon(OcIcons.Check, null, Modifier.size(18.dp)) }) else null,
                                )
                            }
                        }
                    }
                }
                if (rows.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.home_no_match), style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = {
                                query = ""
                                filter = HomeFilter.All
                            }) { Text(stringResource(R.string.home_clear_filters)) }
                        }
                    }
                }
                grouped.forEach { (project, group) ->
                    if (grouped.size > 1) {
                        item(key = "h:$project") {
                            Text(
                                project.substringAfterLast('/'),
                                Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    itemsIndexed(group, key = { _, r -> r.session.id }) { index, row ->
                        SessionListItem(
                            row,
                            position = groupedShape(index, group.size),
                            onClick = { onOpenSession(row.session.id) },
                            onLongClick = { viewModel.togglePin(row.session.id) },
                        )
                    }
                }
            }
        }
    }
    picking?.let { mode ->
        ModalBottomSheet(onDismissRequest = { picking = null }) {
            Text(
                stringResource(if (mode == ProjectPick.Files) R.string.home_browse_files else R.string.home_choose_project),
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            if (state.projects.isEmpty()) {
                Text(stringResource(R.string.home_no_projects), Modifier.padding(horizontal = 24.dp, vertical = 16.dp))
            }
            state.projects.forEach { project ->
                ListItem(
                    headlineContent = { Text(project.displayName) },
                    supportingContent = { Text(project.canonical, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
                    leadingContent = { OcIcon(OcIcons.Folder, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier =
                        Modifier.fillMaxWidth().clickable(role = Role.Button) {
                            picking = null
                            if (mode ==
                                ProjectPick.Files
                            ) {
                                onOpenFiles(project.canonical)
                            } else {
                                viewModel.createSession(project.canonical, onOpenSession)
                            }
                        },
                )
            }
            if (mode == ProjectPick.NewSession) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.home_other_folder)) },
                    supportingContent = { Text(stringResource(R.string.home_other_folder_hint)) },
                    leadingContent = { OcIcon(OcIcons.Add, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier =
                        Modifier.fillMaxWidth().clickable(role = Role.Button) {
                            picking = null
                            folderPicker = true
                        },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (folderPicker) {
        FolderPickerDialog(
            start =
                state.projects
                    .firstOrNull()
                    ?.canonical
                    ?.substringBeforeLast('/', "")
                    ?.ifEmpty { "/" } ?: "/",
            list = viewModel::listFolders,
            onDismiss = { folderPicker = false },
            onPick = {
                folderPicker = false
                viewModel.createSession(it, onOpenSession)
            },
        )
    }
}

@Composable
private fun ProjectCard(
    name: String,
    path: String,
    sessions: Int,
    busy: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.width(176.dp),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OcIcon(if (selected) OcIcons.FolderFill else OcIcons.Folder, null, Modifier.size(20.dp))
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (busy) Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
            }
            Text(
                path,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Text(
                pluralStringResource(R.plurals.home_sessions, sessions, sessions),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FolderPickerDialog(
    start: String,
    list: suspend (String) -> List<String>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var path by remember { mutableStateOf(start) }
    var folders by remember { mutableStateOf<List<String>?>(null) }
    val currentList by androidx.compose.runtime.rememberUpdatedState(list)
    androidx.compose.runtime.LaunchedEffect(path) {
        folders = null
        folders = currentList(path)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_other_folder)) },
        text = {
            Column {
                Text(
                    path,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.height(320.dp)) {
                    if (path != "/") {
                        item(key = "..") {
                            ListItem(
                                headlineContent = { Text("..") },
                                leadingContent = { OcIcon(OcIcons.ArrowUpward, null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier =
                                    Modifier.clickable(role = Role.Button) {
                                        path = path.trimEnd('/').substringBeforeLast('/').ifEmpty { "/" }
                                    },
                            )
                        }
                    }
                    val shown = folders
                    if (shown == null) {
                        item(key = "loading") {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                        }
                    } else {
                        items(shown.size, key = { shown[it] }) { n ->
                            ListItem(
                                headlineContent = { Text(shown[n], maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingContent = { OcIcon(OcIcons.Folder, null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable(role = Role.Button) { path = path.trimEnd('/') + "/" + shown[n] },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(path) }) { Text(stringResource(R.string.home_use_folder)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerTitle(
    name: String,
    state: ConnectionState,
) {
    val (label, color) =
        when (state) {
            ConnectionState.Connecting -> stringResource(R.string.home_connecting) to MaterialTheme.colorScheme.outline
            is ConnectionState.Connected -> stringResource(R.string.home_connected) to MaterialTheme.colorScheme.primary
            is ConnectionState.Reconnecting -> stringResource(R.string.home_reconnecting) to MaterialTheme.colorScheme.tertiary
            is ConnectionState.Offline -> stringResource(R.string.home_offline) to MaterialTheme.colorScheme.error
            ConnectionState.Unauthorized -> stringResource(R.string.home_unauthorized) to MaterialTheme.colorScheme.error
        }
    Column {
        Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (state !is ConnectionState.Connected) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionListItem(
    row: SessionRow,
    position: Shape,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val session = row.session
    val pinLabel = stringResource(R.string.home_pin_toggle)
    ListItem(
        headlineContent = { Text(session.title ?: stringResource(R.string.home_untitled), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            val ago =
                DateUtils.getRelativeTimeSpanString(session.time.updated, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    row.busy -> LoadingIndicator(Modifier.size(32.dp))
                    row.needsInput -> OcIcon(OcIcons.Notifications, stringResource(R.string.home_filter_needs_input))
                    row.pinned -> OcIcon(OcIcons.PushPin, null)
                }
                Text(
                    relativeTime(session.time.updated),
                    Modifier.semantics { contentDescription = ago },
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
        colors =
            ListItemDefaults.colors(
                containerColor =
                    if (row.needsInput) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            ),
        modifier =
            Modifier
                .padding(horizontal = 16.dp, vertical = 1.dp)
                .clip(position)
                .combinedClickable(role = Role.Button, onLongClickLabel = pinLabel, onClick = onClick, onLongClick = onLongClick)
                .semantics { customActions = listOf(CustomAccessibilityAction(pinLabel) { onLongClick().let { true } }) },
    )
}

private enum class HomeFilter(
    val label: Int,
) {
    All(R.string.home_filter_all),
    Running(R.string.home_filter_running),
    NeedsInput(R.string.home_filter_needs_input),
}

private enum class ProjectPick { NewSession, Files }
