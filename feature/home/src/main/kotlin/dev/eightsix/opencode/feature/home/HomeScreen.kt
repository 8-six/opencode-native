package dev.eightsix.opencode.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.data.connection.ConnectionState
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.relativeTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    serverId: String,
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenMcp: () -> Unit,
    onOpenServerSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel<HomeViewModel, HomeViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsState()
    var picking by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HomeFilter.All) }
    val rows =
        remember(state.rows, query, filter) {
            val byFilter =
                when (filter) {
                    HomeFilter.All -> state.rows
                    HomeFilter.Running -> state.rows.filter { it.busy }
                    HomeFilter.NeedsInput -> state.rows.filter { it.needsInput }
                }
            if (query.isBlank()) {
                byFilter
            } else {
                byFilter.filter { r ->
                    (r.session.title.orEmpty() + " " + r.session.location.directory).contains(query.trim(), ignoreCase = true)
                }
            }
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
                    IconButton(onClick = onOpenServerSettings) {
                        OcIcon(OcIcons.Settings, stringResource(R.string.server_settings_title))
                    }
                    val label = stringResource(R.string.mcp_title)
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                        tooltip = { PlainTooltip { Text(label) } },
                        state = rememberTooltipState(),
                    ) {
                        IconButton(onClick = onOpenMcp) { OcIcon(OcIcons.Hub, label) }
                    }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { picking = true },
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
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    modifier = Modifier.size(144.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.Terminal, null, Modifier.size(56.dp)) }
                }
                Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.headlineSmallEmphasized)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 96.dp)) {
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
                if (state.rows.any { it.busy || it.needsInput }) {
                    item {
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeFilter.entries.forEach { f ->
                                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(stringResource(f.label)) })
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
                            position = groupPosition(index, group.size),
                            onClick = { onOpenSession(row.session.id) },
                            onLongClick = { viewModel.togglePin(row.session.id) },
                        )
                    }
                }
            }
        }
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.home_choose_project)) },
            text = {
                if (state.projects.isEmpty()) {
                    Text(stringResource(R.string.home_no_projects))
                } else {
                    Column {
                        state.projects.forEach { project ->
                            ListItem(
                                headlineContent = { Text(project.displayName) },
                                supportingContent = { Text(project.canonical, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
                                leadingContent = { OcIcon(OcIcons.Folder, null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier =
                                    Modifier.fillMaxWidth().clickable {
                                        picking = false
                                        viewModel.createSession(project.canonical, onOpenSession)
                                    },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(dev.eightsix.opencode.core.ui.R.string.action_cancel)) }
            },
        )
    }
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

private fun groupPosition(
    index: Int,
    size: Int,
): RoundedCornerShape {
    val big = 24.dp
    val small = 6.dp
    return when {
        size == 1 -> RoundedCornerShape(big)
        index == 0 -> RoundedCornerShape(big, big, small, small)
        index == size - 1 -> RoundedCornerShape(small, small, big, big)
        else -> RoundedCornerShape(small)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionListItem(
    row: SessionRow,
    position: RoundedCornerShape,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val session = row.session
    ListItem(
        headlineContent = { Text(session.title ?: stringResource(R.string.home_untitled), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                when {
                    row.busy -> LoadingIndicator(Modifier.size(32.dp))
                    row.needsInput -> OcIcon(OcIcons.Chat, stringResource(R.string.home_filter_needs_input))
                    row.pinned -> OcIcon(OcIcons.PushPin, null)
                }
            }
        },
        trailingContent = { Text(relativeTime(session.time.updated), style = MaterialTheme.typography.labelMedium) },
        colors =
            ListItemDefaults.colors(
                containerColor =
                    if (row.needsInput) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            ),
        modifier =
            Modifier
                .padding(horizontal = 12.dp, vertical = 1.dp)
                .clip(position)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    )
}

private enum class HomeFilter(
    val label: Int,
) {
    All(R.string.home_filter_all),
    Running(R.string.home_filter_running),
    NeedsInput(R.string.home_filter_needs_input),
}
