@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.eightsix.opencode.feature.session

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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.data.session.Mentions
import dev.eightsix.opencode.core.data.session.SlashCommands
import dev.eightsix.opencode.core.data.session.TranscriptState
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.PermissionRequest
import dev.eightsix.opencode.core.model.ToolRowMode
import dev.eightsix.opencode.core.ui.OcEmptyState
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.userMessage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionScreen(
    serverId: String,
    sessionId: String,
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenFiles: (String) -> Unit,
    onOpenFile: (directory: String, path: String) -> Unit,
    modifier: Modifier = Modifier,
    key: String? = null,
    viewModel: SessionViewModel =
        hiltViewModel<SessionViewModel, SessionViewModel.Factory>(key = key, creationCallback = { it.create(serverId, sessionId) }),
) {
    val state by viewModel.state.collectAsState()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val actionError by viewModel.actionError.collectAsState()
    val attachments by viewModel.attachments.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    val sheet by viewModel.sheet.collectAsState()
    val appPrefs by viewModel.prefs.collectAsState()
    val jobs by viewModel.jobs.collectAsState()
    val contextState by viewModel.context.collectAsState()
    val listState = rememberLazyListState()
    val view = androidx.compose.ui.platform.LocalView.current
    val keepOn = appPrefs.keepScreenOn && state.isBusy
    androidx.compose.runtime.DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf(false) }
    var agentSheet by remember { mutableStateOf(false) }
    var work by remember { mutableStateOf<WorkKind?>(null) }
    var popup by remember { mutableStateOf(false) }
    val todos = remember(state.messages) { todosOf(state.messages) }
    val modelNames by viewModel.modelNames.collectAsState()
    val agentNames by viewModel.agentNames.collectAsState()
    val defaultAgent by viewModel.defaultAgent.collectAsState()
    LaunchedEffect(state.session?.id) { viewModel.loadLabels() }
    val commands by viewModel.commands.collectAsState()
    val files by viewModel.files.collectAsState()
    val effectiveModel =
        state.session?.model
            ?: state.messages
                .filterIsInstance<dev.eightsix.opencode.core.model.AssistantMessage>()
                .lastOrNull { it.model != null }
                ?.model
    val modelName =
        effectiveModel?.id?.let { modelNames[it] ?: modelLabel(it) } ?: stringResource(R.string.session_default_model)
    val defaultAgentId = agentNames.entries.firstOrNull { it.value == defaultAgent }?.key
    val bottomContent: @Composable () -> Unit = {
        Column(Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
            actionError?.let {
                Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it.userMessage(), Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                    IconButton(onClick = viewModel::dismissActionError) {
                        OcIcon(OcIcons.Close, stringResource(dev.eightsix.opencode.core.ui.R.string.action_dismiss))
                    }
                }
            }
            if (state.error != null && state.messages.isNotEmpty()) {
                Text(
                    stringResource(R.string.session_offline_cached),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.permissions.firstOrNull()?.let { PermissionDock(it, viewModel::reply) }
            state.forms.firstOrNull()?.let { form ->
                FormDock(form, onSubmit = { viewModel.replyForm(form.id, it) }, onDismiss = { viewModel.dismissForm(form.id) })
            }
            state.session?.revert?.let { RevertBar(viewModel::revertClear, viewModel::revertCommit) }
            WorkChips(jobs, todos, onOpen = { work = it })
            Composer(
                state,
                modelLabel = modelName,
                variantLabel = effectiveModel?.variant?.replaceFirstChar { it.uppercase() },
                providerId = effectiveModel?.providerID,
                agentLabel = (state.session?.agent ?: defaultAgentId)?.let { agentNames[it] ?: it },
                onAgents = {
                    agentSheet = true
                    viewModel.openSheet()
                },
                onModels = viewModel::openSheet,
                onSend = viewModel::send,
                attachments = attachments,
                onAttachmentsChange = viewModel::setAttachments,
                onAttachTooLarge = viewModel::attachmentTooLarge,
                onStop = viewModel::stop,
                onCancelQueue = viewModel::cancelQueued,
                commands = commands,
                onTypeSlash = viewModel::loadCommands,
                files = files,
                onTypeMention = viewModel::searchFiles,
                onClearMention = viewModel::clearFiles,
                onPopupChange = { popup = it },
            )
            // The list scrolls behind the floating composer; only the system bar keeps a solid background.
            if (!WindowInsets.isImeVisible) {
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsBottomHeight(WindowInsets.navigationBars)
                        .background(MaterialTheme.colorScheme.background),
                )
            }
        }
    }
    Scaffold(
        modifier = modifier.imePadding().nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                scrollBehavior = scroll,
                title = {
                    Text(
                        state.session?.title ?: stringResource(R.string.session_untitled),
                        Modifier
                            .clickable(
                                role = androidx.compose.ui.semantics.Role.Button,
                                onClickLabel = stringResource(R.string.session_info),
                            ) {
                                viewModel.openContext()
                                info = true
                            }.fillMaxWidth()
                            .padding(vertical = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        state.session
                            ?.location
                            ?.directory
                            ?.let(onOpenFiles)
                    }) {
                        OcIcon(OcIcons.FolderOpen, stringResource(R.string.session_files))
                    }
                    IconButton(onClick = onOpenTerminal) { OcIcon(OcIcons.Terminal, stringResource(R.string.session_terminal)) }
                    var menu by remember { mutableStateOf(false) }
                    IconButton(onClick = { menu = true }) { OcIcon(OcIcons.MoreVert, stringResource(R.string.session_menu)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        MenuRow(OcIcons.Archive, R.string.session_archive) {
                            menu = false
                            viewModel.archive(onBack)
                        }
                        MenuRow(OcIcons.Compress, R.string.session_compact) {
                            menu = false
                            viewModel.compact()
                        }
                        MenuRow(OcIcons.ForkRight, R.string.session_fork) {
                            menu = false
                            viewModel.fork(onOpenSession)
                        }
                        HorizontalDivider()
                        MenuRow(OcIcons.Delete, R.string.session_delete, destructive = true) {
                            menu = false
                            confirmDelete = true
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (info) {
            SessionInfoSheet(
                session = state.session,
                messageCount = state.messages.size,
                modelName = modelName,
                effort = effectiveModel?.variant?.replaceFirstChar { it.uppercase() },
                context = contextState,
                turns = remember(state.messages) { turnsOf(state.messages) },
                onRename = viewModel::rename,
                onPick = { turn ->
                    info = false
                    scope.launch { listState.animateScrollToItem((state.messages.size - 1 - turn.messageIndex).coerceAtLeast(0)) }
                },
                onDismiss = {
                    info = false
                    viewModel.closeContext()
                },
            )
        }
        work?.let { kind ->
            val empty =
                if (kind ==
                    WorkKind.Todos
                ) {
                    todos.none { it.open }
                } else {
                    jobs.none { (it.kind == "subagent") == (kind == WorkKind.Agents) }
                }
            LaunchedEffect(empty) { if (empty) work = null }
            WorkSheet(kind, jobs, todos, viewModel::cancelJob, onDismiss = { work = null })
        }
        sheet?.let {
            if (agentSheet) {
                AgentSheet(
                    it.agents,
                    current = state.session?.agent ?: defaultAgentId,
                    onAgent = {
                        agentSheet = false
                        viewModel.chooseAgent(it)
                    },
                    onDismiss = {
                        agentSheet = false
                        viewModel.closeSheet()
                    },
                )
            } else {
                ModelSheet(
                    it,
                    current = effectiveModel,
                    onModel = viewModel::chooseModel,
                    onEffort = viewModel::chooseEffort,
                    onDismiss = viewModel::closeSheet,
                    visibility =
                        ModelVisibility(
                            serverId,
                            appPrefs.favoriteModels,
                            appPrefs.hiddenModels,
                            viewModel::toggleFavoriteModel,
                            viewModel::setModelHidden,
                        ),
                )
            }
        }
        if (confirmDelete) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text(stringResource(R.string.session_delete_title)) },
                text = { Text(stringResource(R.string.session_delete_body)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDelete = false
                        viewModel.delete(onBack)
                    }) { Text(stringResource(R.string.session_delete), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = false }) {
                        Text(stringResource(dev.eightsix.opencode.core.ui.R.string.action_cancel))
                    }
                },
            )
        }
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    !state.loaded -> {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    }

                    state.error != null && state.messages.isEmpty() -> {
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.error!!.userMessage(), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = viewModel::retry) {
                                Text(stringResource(dev.eightsix.opencode.core.ui.R.string.action_retry))
                            }
                        }
                    }

                    state.messages.isEmpty() -> {
                        OcEmptyState(
                            OcIcons.Chat,
                            stringResource(R.string.session_empty),
                            Modifier.align(Alignment.Center),
                        )
                    }

                    else -> {
                        val directory =
                            state.session
                                ?.location
                                ?.directory
                                .orEmpty()
                        CompositionLocalProvider(
                            LocalToolDisplay provides
                                ToolDisplay(appPrefs.toolRows == ToolRowMode.Compact, appPrefs.groupTools, appPrefs.thinking),
                            LocalTranscriptList provides listState,
                            androidx.compose.ui.platform.LocalDensity provides
                                androidx.compose.ui.unit.Density(
                                    androidx.compose.ui.platform.LocalDensity.current.density,
                                    androidx.compose.ui.platform.LocalDensity.current.fontScale * appPrefs.transcriptTextPercent / PERCENT,
                                ),
                            dev.eightsix.opencode.core.ui.LocalScrollWideTables provides appPrefs.scrollWideTables,
                            dev.eightsix.opencode.core.ui.LocalPathOpener provides { path ->
                                if (path.startsWith(directory + "/")) {
                                    onOpenFile(directory, path.removePrefix(directory + "/"))
                                } else if (path.startsWith("/")) {
                                    onOpenFile(path.substringBeforeLast('/', "/").ifEmpty { "/" }, path.substringAfterLast('/'))
                                } else {
                                    onOpenFile(directory, path.removePrefix("./"))
                                }
                            },
                        ) {
                            Transcript(
                                state,
                                listState,
                                0.dp,
                                viewModel::loadOlder,
                                viewModel::revertTo,
                            )
                        }
                    }
                }
                if (popup) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA)))
                }
            }
            bottomContent()
        }
    }
}

@Composable
private fun Transcript(
    state: TranscriptState,
    list: androidx.compose.foundation.lazy.LazyListState,
    bottomInset: androidx.compose.ui.unit.Dp,
    onLoadOlder: () -> Unit,
    onRevert: (String) -> Unit,
) {
    val items = remember(state.messages) { state.messages.asReversed() }
    val currentLoadOlder by rememberUpdatedState(onLoadOlder)
    val hasOlder = state.olderCursor != null
    LaunchedEffect(list, hasOlder) {
        snapshotFlow {
            val info = list.layoutInfo
            info.visibleItemsInfo.lastOrNull()?.index to info.totalItemsCount
        }.collect { (last, total) ->
            if (last != null && last >= total - 3 && hasOlder) currentLoadOlder()
        }
    }
    val newestId = items.firstOrNull()?.id
    LaunchedEffect(newestId) { if (newestId != null) list.animateScrollToItem(0) }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        reverseLayout = true,
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = bottomInset + 10.dp),
    ) {
        // Spacing sits on each message, not between items, so a message that draws nothing adds no gap.
        items(items, key = { it.id }) { MessageItem(it, onRevert, Modifier.animateItem().padding(vertical = 6.dp)) }
        if (state.loadingOlder) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun PermissionDock(
    request: PermissionRequest,
    onReply: (String, String) -> Unit,
) {
    Surface(
        Modifier.fillMaxWidth().padding(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.session_permission_title), style = MaterialTheme.typography.titleMedium)
            Text(request.action, style = MaterialTheme.typography.bodyLarge)
            request.resources.take(MAX_RESOURCES).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onReply(request.id, "once") }) { Text(stringResource(R.string.session_permission_once)) }
                OutlinedButton(onClick = { onReply(request.id, "always") }) { Text(stringResource(R.string.session_permission_always)) }
                TextButton(onClick = { onReply(request.id, "reject") }) { Text(stringResource(R.string.session_permission_reject)) }
            }
        }
    }
}

@Composable
private fun Composer(
    state: TranscriptState,
    modelLabel: String,
    variantLabel: String?,
    providerId: String?,
    agentLabel: String?,
    onAgents: () -> Unit,
    onModels: () -> Unit,
    onSend: (String, List<dev.eightsix.opencode.core.network.PromptFileInput>) -> Unit,
    attachments: List<dev.eightsix.opencode.core.network.PromptFileInput>,
    onAttachmentsChange: (List<dev.eightsix.opencode.core.network.PromptFileInput>) -> Unit,
    onAttachTooLarge: () -> Unit,
    onStop: () -> Unit,
    onCancelQueue: (String) -> Unit,
    commands: List<dev.eightsix.opencode.core.model.CommandInfo>,
    onTypeSlash: () -> Unit,
    files: List<dev.eightsix.opencode.core.model.FsEntry>,
    onTypeMention: (String) -> Unit,
    onClearMention: () -> Unit,
    onPopupChange: (Boolean) -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val text = value.text
    val head = text.take(value.selection.end)
    val setText = { s: String -> value = TextFieldValue(s, TextRange(s.length)) }
    val currentOnTypeSlash by rememberUpdatedState(onTypeSlash)
    val query = SlashCommands.query(text)
    LaunchedEffect(query != null) { if (query != null) currentOnTypeSlash() }
    val mention = Mentions.query(head)
    val currentOnMention by rememberUpdatedState(onTypeMention)
    val currentOnClear by rememberUpdatedState(onClearMention)
    LaunchedEffect(mention) {
        if (mention == null) {
            currentOnClear()
        } else {
            kotlinx.coroutines.delay(MENTION_DEBOUNCE_MS)
            currentOnMention(mention)
        }
    }
    val slashMatches =
        if (query ==
            null
        ) {
            emptyList()
        } else {
            commands.filter { it.name.startsWith(query, ignoreCase = true) }.take(MAX_SUGGESTIONS)
        }
    val popupOpen = (mention != null && files.isNotEmpty()) || slashMatches.isNotEmpty()
    val currentOnPopup by rememberUpdatedState(onPopupChange)
    LaunchedEffect(popupOpen) { currentOnPopup(popupOpen) }
    Column {
        if (mention != null && files.isNotEmpty()) {
            SuggestionList(mention) {
                files.filter { it.path.contains(mention.orEmpty().substringAfterLast('/'), ignoreCase = true) }.forEach { f ->
                    ListItem(
                        headlineContent = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent =
                            f.path.takeIf { it != f.name }?.let { p ->
                                { Text(p, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) }
                            },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier =
                            Modifier.clickable {
                                val inserted = Mentions.insert(head, f.path)
                                value = TextFieldValue(inserted + text.drop(head.length), TextRange(inserted.length))
                            },
                    )
                }
            }
        }
        if (query != null) {
            val matches = slashMatches
            if (matches.isNotEmpty()) {
                SuggestionList(query) {
                    matches.forEach { cmd ->
                        ListItem(
                            headlineContent = { Text("/" + cmd.name) },
                            supportingContent = cmd.description?.let { d -> { Text(d, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { setText("/" + cmd.name + " ") },
                        )
                    }
                }
            }
        }
        state.inbox.forEach { item ->
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.session_queued) + ": " + item.payload.text,
                    Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge,
                )
                IconButton(onClick = { onCancelQueue(item.id) }) {
                    OcIcon(OcIcons.Close, stringResource(R.string.session_queued_cancel))
                }
            }
        }
        AttachmentStrip(attachments, onRemove = { onAttachmentsChange(attachments - it) })
        val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val field: @Composable (Modifier) -> Unit = { m ->
            TextField(
                value = value,
                onValueChange = { value = it },
                modifier = m,
                placeholder = { Text(stringResource(R.string.session_composer_hint)) },
                textStyle = MaterialTheme.typography.bodyLarge,
                maxLines = if (landscape) 2 else MAX_LINES,
                colors =
                    TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
            )
        }
        val attach: @Composable () -> Unit = {
            AttachButton(onPick = { onAttachmentsChange(attachments + it) }, onTooLarge = onAttachTooLarge)
        }
        val send: @Composable () -> Unit = {
            if (state.isBusy && text.isBlank()) {
                FilledIconButton(onClick = onStop, modifier = Modifier.size(44.dp)) {
                    OcIcon(OcIcons.Stop, stringResource(R.string.session_stop))
                }
            } else {
                FilledIconButton(
                    modifier = Modifier.size(44.dp),
                    onClick = {
                        onSend(text, attachments)
                        setText("")
                        onAttachmentsChange(emptyList())
                    },
                    enabled = text.isNotBlank() || attachments.isNotEmpty(),
                ) { OcIcon(OcIcons.ArrowUpward, stringResource(R.string.session_send)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        ) {
            Surface(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
            ) {
                if (landscape) {
                    // One row: the keyboard leaves little height in landscape, and the text must stay visible.
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        attach()
                        field(Modifier.weight(1f))
                        AgentChip(agentLabel, onAgents)
                        ModelChip(modelLabel, variantLabel, providerId, onModels, Modifier.widthIn(max = 200.dp))
                        send()
                    }
                } else {
                    Column(Modifier.padding(bottom = 4.dp)) {
                        field(Modifier.fillMaxWidth())
                        Row(
                            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                attach()
                                ModelChip(modelLabel, variantLabel, providerId, onModels, Modifier.weight(1f, fill = false))
                                AgentChip(agentLabel, onAgents)
                            }
                            send()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionList(
    resetKey: Any?,
    content: @Composable () -> Unit,
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * SUGGESTION_MAX_SCREEN_FRACTION).dp
    Surface(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().heightIn(max = maxHeight),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) { androidx.compose.runtime.key(resetKey) { Column(Modifier.verticalScroll(rememberScrollState())) { content() } } }
}

private const val SCRIM_ALPHA = 0.32f
private const val PERCENT = 100f
private const val MAX_RESOURCES = 3
private const val MAX_SUGGESTIONS = 5
private const val SUGGESTION_MAX_SCREEN_FRACTION = 0.4f
private const val MENTION_DEBOUNCE_MS = 150L
private const val MAX_LINES = 6

@Composable
private fun RenameDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.session_rename)) },
        text = {
            val focus =
                remember {
                    androidx.compose.ui.focus
                        .FocusRequester()
                }
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                title,
                { title = it },
                Modifier.focusRequester(focus),
                label = { Text(stringResource(R.string.session_rename_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(title) }, enabled = title.isNotBlank()) { Text(stringResource(R.string.session_rename_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(dev.eightsix.opencode.core.ui.R.string.action_cancel)) } },
    )
}

@Composable
private fun RevertBar(
    onRestore: () -> Unit,
    onApply: () -> Unit,
) {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.revert_banner), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        TextButton(onClick = onRestore) { Text(stringResource(R.string.revert_restore)) }
        TextButton(onClick = onApply) { Text(stringResource(R.string.revert_apply)) }
    }
}

/** "deepseek-v4.1-flash-free" becomes "Deepseek V4.1 Flash Free" until the real name is known. */
private fun modelLabel(id: String): String =
    id
        .split('-', '_')
        .filter {
            it.isNotEmpty() && !it.equals("free", ignoreCase = true)
        }.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

@Composable
private fun ModelChip(
    label: String,
    variant: String?,
    providerId: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = CircleShape,
        color = androidx.compose.ui.graphics.Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.fillMaxHeight().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (providerId != null) {
                dev.eightsix.opencode.core.ui
                    .ProviderBadge(providerId, size = 20.dp)
            }
            Text(
                label,
                Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
            )
            val cfg = androidx.compose.ui.platform.LocalConfiguration.current
            if (variant != null && cfg.screenWidthDp >= 320) {
                Text(variant, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** The active agent; opens its own drawer. */
@Composable
private fun AgentChip(
    label: String?,
    onClick: () -> Unit,
) {
    if (label == null) return
    Surface(
        onClick = onClick,
        modifier = Modifier.height(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OcIcon(OcIcons.SmartToy, null, Modifier.size(18.dp))
            Text(label.replaceFirstChar { it.uppercase() }, maxLines = 1, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun MenuRow(
    icon: Int,
    label: Int,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    DropdownMenuItem(
        text = { Text(stringResource(label), color = color) },
        leadingIcon = { CompositionLocalProvider(LocalContentColor provides color) { OcIcon(icon, null) } },
        onClick = onClick,
    )
}
