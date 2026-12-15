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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcRow
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.groupedShape
import dev.eightsix.opencode.core.ui.relativeTime
import dev.eightsix.opencode.core.ui.userMessage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    serverId: String,
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenServerSettings: () -> Unit,
    onOpenFiles: (String) -> Unit,
    onNewProject: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDirectory: (String) -> Unit = {},
    canGoBack: Boolean = true,
    viewModel: HomeViewModel = hiltViewModel<HomeViewModel, HomeViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsState()
    val reduceMotion = LocalReduceMotion.current
    val currentOnDirectory by rememberUpdatedState(onDirectory)
    LaunchedEffect(state.projects) {
        state.projects
            .firstOrNull()
            ?.canonical
            ?.let { currentOnDirectory(it) }
    }
    var picking by remember { mutableStateOf<ProjectPick?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    val snackbars = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val unarchivedText = stringResource(R.string.home_unarchived)
    val undoText = stringResource(R.string.home_undo)
    val archived by viewModel.archived.collectAsState()
    val archivedError by viewModel.archivedError.collectAsState()
    val archivedLoading by viewModel.archivedLoading.collectAsState()
    val archiveFailedText = stringResource(R.string.home_archive_failed)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.Unarchived -> {
                    showArchived = false
                    scope.launch {
                        val result =
                            snackbars.showSnackbar(
                                unarchivedText,
                                actionLabel = undoText,
                                duration = androidx.compose.material3.SnackbarDuration.Short,
                            )
                        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                            viewModel.archiveAgain(event.sessionId)
                        }
                    }
                }

                is HomeEvent.Error -> {
                    scope.launch { snackbars.showSnackbar(archiveFailedText) }
                }
            }
        }
    }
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
    val grouped = remember(rows) { groupByDate(rows) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = {
            dev.eightsix.opencode.core.ui
                .OcSnackbarHost(snackbars)
        },
        topBar = {
            OcTopBar(
                title = { ServerTitle(state.serverName, state.connection) },
                navigationIcon = {
                    val drawer = dev.eightsix.opencode.core.ui.LocalDrawerController.current
                    if (drawer != null) {
                        IconButton(onClick = drawer) {
                            OcIcon(OcIcons.Menu, stringResource(dev.eightsix.opencode.core.ui.R.string.action_open_navigation))
                        }
                    } else if (canGoBack) {
                        IconButton(onClick = onBack) {
                            OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                        }
                    }
                },
                actions = {
                    val archivedLabel = stringResource(R.string.home_archived_title)
                    IconButton(onClick = {
                        showArchived = true
                        viewModel.loadArchived()
                    }) { OcIcon(OcIcons.Archive, archivedLabel) }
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
            dev.eightsix.opencode.core.ui.OcExtendedFab(
                text = stringResource(R.string.home_new_session),
                onClick = { picking = ProjectPick.NewSession },
            )
        },
    ) { padding ->
        if (showArchived) {
            dev.eightsix.opencode.core.ui.OcConfirmDialog(
                title = stringResource(R.string.home_archived_title),
                body = "",
                confirmLabel = null,
                onConfirm = {},
                onDismiss = { showArchived = false },
                dismissLabel = stringResource(dev.eightsix.opencode.core.ui.R.string.action_dismiss),
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when {
                        archivedError != null -> {
                            dev.eightsix.opencode.core.ui.OcErrorState(
                                title = stringResource(R.string.home_archived_error),
                                body = archivedError!!.userMessage(),
                                onRetry = viewModel::loadArchived,
                            )
                        }

                        archivedLoading && archived.isEmpty() -> {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                LoadingIndicator()
                            }
                        }

                        archived.isEmpty() -> {
                            Text(stringResource(R.string.home_archived_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        else -> {
                            archived.forEach { row ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        row.session.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.home_untitled),
                                        Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    OcButton(onClick = { viewModel.unarchive(row.session.id) }) {
                                        Text(stringResource(R.string.home_unarchive))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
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
                            OcButton(onClick = {
                                query = ""
                                filter = HomeFilter.All
                            }) { Text(stringResource(R.string.home_clear_filters)) }
                        }
                    }
                }
                grouped.forEach { (label, group) ->
                    item(key = "h:$label") {
                        dev.eightsix.opencode.core.ui.OcGroupTitle(
                            label.res,
                            Modifier
                                .then(if (reduceMotion) Modifier else Modifier.animateItem())
                                .padding(start = OcDimens.sizes.rowPadH, top = OcDimens.sizes.sectionTop),
                        )
                    }
                    itemsIndexed(group, key = { _, r -> r.session.id }) { index, row ->
                        SessionListItem(
                            row,
                            position = groupedShape(index, group.size),
                            modifier = if (reduceMotion) Modifier else Modifier.animateItem(),
                            onClick = { onOpenSession(row.session.id) },
                            onLongClick = { viewModel.togglePin(row.session.id) },
                        )
                    }
                }
            }
        }
    }
    picking?.let { mode ->
        dev.eightsix.opencode.core.ui.OcModalSheet(onDismissRequest = { picking = null }) {
            Text(
                stringResource(if (mode == ProjectPick.Files) R.string.home_browse_files else R.string.home_choose_project),
                Modifier.padding(horizontal = OcDimens.sizes.rowPadH, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            if (state.projects.isEmpty()) {
                Text(stringResource(R.string.home_no_projects), Modifier.padding(horizontal = OcDimens.sizes.rowPadH, vertical = 16.dp))
            }
            state.projects.forEach { project ->
                OcRow(
                    project.displayName,
                    below =
                        project.canonical.takeIf { it != project.displayName }?.let { path ->
                            { Text(path, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) }
                        },
                    leading = {
                        dev.eightsix.opencode.core.ui
                            .OcIconBadge(OcIcons.Folder)
                    },
                    modifier =
                        Modifier.fillMaxWidth().clickable(role = Role.Button) {
                            picking = null
                            if (mode == ProjectPick.Files) {
                                onOpenFiles(project.canonical)
                            } else {
                                viewModel.createSession(project.canonical, onOpenSession)
                            }
                        },
                )
            }
            if (mode == ProjectPick.NewSession) {
                OcRow(
                    stringResource(R.string.home_other_folder),
                    supporting = stringResource(R.string.home_other_folder_hint),
                    leading = {
                        dev.eightsix.opencode.core.ui
                            .OcIconBadge(OcIcons.Add)
                    },
                    modifier =
                        Modifier.fillMaxWidth().clickable(role = Role.Button) {
                            picking = null
                            onNewProject(
                                state.projects
                                    .firstOrNull()
                                    ?.canonical
                                    ?.substringBeforeLast('/', "")
                                    ?.ifEmpty { "/" } ?: "/",
                            )
                        },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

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
    modifier: Modifier = Modifier,
) {
    val session = row.session
    val pinLabel = stringResource(R.string.home_pin_toggle)
    Surface(
        modifier.padding(horizontal = OcDimens.sizes.rowPadH, vertical = OcDimens.seam / 2),
        color = if (row.needsInput) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = position,
    ) {
        OcRow(
            session.title ?: stringResource(R.string.home_untitled),
            Modifier
                .combinedClickable(role = Role.Button, onLongClickLabel = pinLabel, onClick = onClick, onLongClick = onLongClick)
                .semantics { customActions = listOf(CustomAccessibilityAction(pinLabel) { onLongClick().let { true } }) },
            titleMaxLines = 1,
            trailing = {
                val ago =
                    DateUtils
                        .getRelativeTimeSpanString(session.time.updated, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                        .toString()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                        when {
                            row.needsInput -> OcIcon(OcIcons.Notifications, stringResource(R.string.home_filter_needs_input))
                            row.pinned -> OcIcon(OcIcons.PushPin, null)
                        }
                    }
                    // Fixed slot: the pin icon never shifts with the width of the time text.
                    Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterEnd) {
                        if (row.busy) {
                            LoadingIndicator(Modifier.size(28.dp))
                        } else {
                            SessionTime(session.time.updated, Modifier.semantics { contentDescription = ago })
                        }
                    }
                }
            },
        )
    }
}

private enum class HomeFilter(
    val label: Int,
) {
    All(R.string.home_filter_all),
    Running(R.string.home_filter_running),
    NeedsInput(R.string.home_filter_needs_input),
}

private enum class ProjectPick { NewSession, Files }

/** Time since [epochMs] in mono; under a minute it is a primary dot instead of the word "now". */
@Composable
internal fun SessionTime(
    epochMs: Long,
    modifier: Modifier = Modifier,
) {
    val minutes = ((System.currentTimeMillis() - epochMs) / 60_000).coerceAtLeast(0)
    if (minutes < 1) {
        Box(modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
    } else {
        Text(
            relativeTime(epochMs),
            modifier,
            style = MaterialTheme.typography.labelMedium,
            fontFamily =
                dev.eightsix.opencode.core.ui
                    .ocMonoFamily(),
            maxLines = 1,
            softWrap = false,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private enum class DateGroup(
    val res: Int,
) {
    Pinned(R.string.home_group_pinned),
    Today(R.string.home_group_today),
    Yesterday(R.string.home_group_yesterday),
    Week(R.string.home_group_week),
    Month(R.string.home_group_month),
    Older(R.string.home_group_older),
}

private fun groupByDate(rows: List<SessionRow>): List<Pair<DateGroup, List<SessionRow>>> {
    val zone = java.time.ZoneId.systemDefault()
    val today = java.time.LocalDate.now(zone)

    fun group(row: SessionRow): DateGroup {
        if (row.pinned) return DateGroup.Pinned
        val days =
            java.time.temporal.ChronoUnit.DAYS.between(
                java.time.Instant
                    .ofEpochMilli(row.session.time.updated)
                    .atZone(zone)
                    .toLocalDate(),
                today,
            )
        return when {
            days <= 0 -> DateGroup.Today
            days == 1L -> DateGroup.Yesterday
            days < 7 -> DateGroup.Week
            days < 30 -> DateGroup.Month
            else -> DateGroup.Older
        }
    }
    val byGroup = rows.groupBy(::group)
    return DateGroup.entries.mapNotNull { g -> byGroup[g]?.let { g to it } }
}
