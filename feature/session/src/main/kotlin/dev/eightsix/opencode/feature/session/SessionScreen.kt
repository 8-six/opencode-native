@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.eightsix.opencode.feature.session

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.data.session.Mentions
import dev.eightsix.opencode.core.data.session.SlashCommands
import dev.eightsix.opencode.core.data.session.TranscriptState
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.model.MotionPreference
import dev.eightsix.opencode.core.model.PermissionRequest
import dev.eightsix.opencode.core.model.ToolRowMode
import dev.eightsix.opencode.core.ui.LocalDrawerController
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcConfirmDialog
import dev.eightsix.opencode.core.ui.OcDrawerMenu
import dev.eightsix.opencode.core.ui.OcEmptyState
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcMenu
import dev.eightsix.opencode.core.ui.OcMenuGroup
import dev.eightsix.opencode.core.ui.OcMenuItem
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.userMessage
import kotlinx.coroutines.Job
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
    onOpenIntegrations: () -> Unit = {},
    onDirectory: (String) -> Unit = {},
    key: String? = null,
    viewModel: SessionViewModel =
        hiltViewModel<SessionViewModel, SessionViewModel.Factory>(key = key, creationCallback = { it.create(serverId, sessionId) }),
) {
    val state by viewModel.state.collectAsState()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val actionError by viewModel.actionError.collectAsState()
    val attachments by viewModel.attachments.collectAsState()
    val prefill by viewModel.prefill.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
    val sheet by viewModel.sheet.collectAsState()
    val appPrefs by viewModel.prefs.collectAsState()
    val jobs by viewModel.jobs.collectAsState()
    val goal by viewModel.goal.collectAsState()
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
    val modelLimits by viewModel.modelLimits.collectAsState()
    val followUi = remember { FollowUi() }
    val reduceMotion = LocalReduceMotion.current
    val agentNames by viewModel.agentNames.collectAsState()
    val defaultAgent by viewModel.defaultAgent.collectAsState()
    LaunchedEffect(state.session?.id) { viewModel.loadLabels() }
    val currentOnDirectory by rememberUpdatedState(onDirectory)
    LaunchedEffect(state.session?.location?.directory) {
        state.session
            ?.location
            ?.directory
            ?.takeIf { it.isNotBlank() }
            ?.let { currentOnDirectory(it) }
    }
    val commands by viewModel.commands.collectAsState()
    val files by viewModel.files.collectAsState()
    val questionForm = state.forms.firstOrNull { isQuestionForm(it) }
    val dockForm = state.forms.firstOrNull { !isQuestionForm(it) }
    val effectiveModel =
        state.session?.model
            ?: state.messages
                .filterIsInstance<dev.eightsix.opencode.core.model.AssistantMessage>()
                .lastOrNull { it.model != null }
                ?.model
    val modelName =
        effectiveModel?.id?.let { modelNames[it] ?: modelLabel(it) } ?: stringResource(R.string.session_default_model)
    val defaultAgentId = agentNames.entries.firstOrNull { it.value == defaultAgent }?.key
    val contextLimit = effectiveModel?.let { modelLimits[it.providerID + "/" + it.id] } ?: 0L
    val contextFill = remember(state.messages, contextLimit) { contextFill(state.messages, contextLimit) }
    val bottomContent: @Composable () -> Unit = {
        Column(Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
            // Notices and docks keep a solid background; the chips and the space around the composer float over the chat.
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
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
                dockForm?.let { form ->
                    FormDock(form, onSubmit = { viewModel.replyForm(form.id, it) }, onDismiss = { viewModel.dismissForm(form.id) })
                }
                state.session?.revert?.let { revert ->
                    val ids = revertedIds(state.messages, revert.messageID)
                    val count =
                        state.messages.count {
                            it.id in ids &&
                                (
                                    it is dev.eightsix.opencode.core.model.UserMessage ||
                                        it is dev.eightsix.opencode.core.model.AssistantMessage
                                )
                        }
                    RevertBar(count, revert.files.size, viewModel::revertClear, viewModel::revertCommit)
                }
            }
            CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.weight(1f)) { WorkChips(jobs, todos, goal, onOpen = { work = it }) }
                    dev.eightsix.opencode.core.ui.OcAnimatedVisibility(
                        visible = followUi.jumpVisible,
                        enter = if (reduceMotion) fadeIn(tween(120)) else fadeIn(tween(160)) + scaleIn(tween(200), initialScale = 0.8f),
                        exit = if (reduceMotion) fadeOut(tween(100)) else fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 0.8f),
                    ) {
                        JumpToLatestButton(newCount = followUi.pendingNew, onClick = { followUi.jump() })
                    }
                }
            }
            Composer(
                state,
                modelLabel = modelName,
                variantLabel = shownEffort(effectiveModel?.variant, appPrefs.showDefaultEffort),
                providerId = effectiveModel?.providerID,
                agentLabel = (state.session?.agent ?: defaultAgentId)?.let { agentNames[it] ?: it },
                onAgents = {
                    agentSheet = true
                    viewModel.openSheet()
                },
                onModels = viewModel::openSheet,
                onSend = { text, files ->
                    followUi.jump()
                    viewModel.send(text, files)
                },
                prefill = prefill,
                onPrefillUse = viewModel::clearPrefill,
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
                question = questionForm,
                onReplyQuestion = viewModel::replyForm,
                onDismissQuestion = viewModel::dismissForm,
                reduceMotion = reduceMotion,
                enterToSend = appPrefs.enterToSend,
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
        modifier =
            modifier
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            OcTopBar(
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
                    LocalDrawerController.current?.let { OcDrawerMenu(it) }
                    var menu by remember { mutableStateOf(false) }
                    val menuButton: @Composable () -> Unit = {
                        androidx.compose.material3.FilledTonalIconButton(onClick = {
                            menu = true
                        }) { OcIcon(OcIcons.MoreVert, stringResource(R.string.session_menu)) }
                    }
                    val fill = contextFill
                    if (fill != null) ContextRing(fill) { menuButton() } else menuButton()
                    OcMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        OcMenuGroup {
                            OcMenuItem(
                                stringResource(R.string.session_files),
                                onClick = {
                                    menu = false
                                    state.session
                                        ?.location
                                        ?.directory
                                        ?.let(onOpenFiles)
                                },
                                icon = OcIcons.FolderOpen,
                            )
                            OcMenuItem(
                                stringResource(R.string.session_terminal),
                                onClick = {
                                    menu = false
                                    onOpenTerminal()
                                },
                                icon = OcIcons.Terminal,
                            )
                        }
                        OcMenuGroup {
                            OcMenuItem(
                                stringResource(R.string.session_archive),
                                onClick = {
                                    menu = false
                                    confirmArchive = true
                                },
                                icon = OcIcons.Archive,
                            )
                            OcMenuItem(
                                stringResource(R.string.session_compact),
                                onClick = {
                                    menu = false
                                    viewModel.compact()
                                },
                                icon = OcIcons.Compress,
                            )
                            OcMenuItem(
                                stringResource(R.string.session_fork),
                                onClick = {
                                    menu = false
                                    viewModel.fork(null, onOpenSession)
                                },
                                icon = OcIcons.ForkRight,
                            )
                        }
                        OcMenuGroup {
                            OcMenuItem(
                                stringResource(R.string.session_delete),
                                onClick = {
                                    menu = false
                                    confirmDelete = true
                                },
                                icon = OcIcons.Delete,
                                destructive = true,
                            )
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
                when (kind) {
                    WorkKind.Todos -> todos.none { it.open }
                    WorkKind.Goal -> goal == null
                    WorkKind.Agents -> jobs.none { it.kind == "subagent" }
                    WorkKind.Commands -> jobs.none { it.kind != "subagent" }
                }
            LaunchedEffect(empty) { if (empty) work = null }
            WorkSheet(
                kind,
                jobs,
                todos,
                goal,
                viewModel::cancelJob,
                viewModel::goalCommand,
                onOpenSession = { childId ->
                    work = null
                    onOpenSession(childId)
                },
                onDismiss = { work = null },
            )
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
                            appPrefs.modelVariants,
                            viewModel::toggleFavoriteModel,
                            viewModel::setModelHidden,
                        ),
                )
            }
        }
        if (confirmDelete) {
            OcConfirmDialog(
                stringResource(R.string.session_delete_title),
                stringResource(R.string.session_delete_body),
                stringResource(R.string.session_delete),
                onConfirm = {
                    confirmDelete = false
                    viewModel.delete(onBack)
                },
                onDismiss = { confirmDelete = false },
                destructive = true,
            )
        }
        if (confirmArchive) {
            OcConfirmDialog(
                stringResource(R.string.session_archive_title),
                stringResource(R.string.session_archive_body),
                stringResource(R.string.session_archive),
                onConfirm = {
                    confirmArchive = false
                    viewModel.archive(onBack)
                },
                onDismiss = { confirmArchive = false },
            )
        }
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                var bottomHeight by remember { mutableIntStateOf(0) }
                val bottomInset = with(LocalDensity.current) { bottomHeight.toDp() }
                when {
                    !state.loaded -> {
                        LoadingIndicator(Modifier.align(Alignment.Center))
                    }

                    state.error != null && state.messages.isEmpty() -> {
                        dev.eightsix.opencode.core.ui.OcErrorCard(
                            state.error!!.userMessage(),
                            Modifier.align(Alignment.Center).padding(16.dp),
                        ) {
                            OcButton(onClick = viewModel::retry) {
                                Text(stringResource(dev.eightsix.opencode.core.ui.R.string.action_retry))
                            }
                        }
                    }

                    state.messages.isEmpty() && questionForm == null -> {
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
                            LocalSessionDirectory provides directory,
                            LocalShowDefaultEffort provides appPrefs.showDefaultEffort,
                            LocalToolDisplay provides
                                ToolDisplay(
                                    appPrefs.toolRows == ToolRowMode.Compact,
                                    appPrefs.groupTools,
                                    appPrefs.thinking,
                                    sheet = appPrefs.toolDetail == dev.eightsix.opencode.core.model.ToolDetail.Sheet,
                                ),
                            LocalTranscriptList provides listState,
                            LocalModelNames provides modelNames,
                            LocalReduceMotion provides reduceMotion,
                            LocalMessageActions provides
                                remember(state.isBusy) {
                                    MessageActions(
                                        busy = state.isBusy,
                                        onRevert = viewModel::revertTo,
                                        onEdit = viewModel::editMessage,
                                        onFork = { before -> viewModel.fork(before, onOpenSession) },
                                        onRetry = viewModel::retryAnswer,
                                        onSwitchModel = viewModel::openSheet,
                                        onOpenProviders = onOpenIntegrations,
                                    )
                                },
                            LocalToolMediaLoader provides
                                remember(viewModel) {
                                    { media ->
                                        try {
                                            viewModel.readToolMedia(media)
                                        } catch (c: kotlinx.coroutines.CancellationException) {
                                            throw c
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                },
                            LocalToolFileReader provides
                                remember(viewModel) {
                                    { path ->
                                        try {
                                            viewModel.readToolFile(path)
                                        } catch (c: kotlinx.coroutines.CancellationException) {
                                            throw c
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                },
                            LocalShellOutputFetcher provides
                                remember(viewModel) {
                                    { shellId: String, cursor: Long -> viewModel.readShellOutput(shellId, cursor) }
                                },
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
                                bottomInset,
                                viewModel::loadOlder,
                                questionForm = questionForm,
                                reduceMotion = reduceMotion,
                                followUi = followUi,
                            )
                        }
                    }
                }
                PopupScrim(popup)
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bottomHeight = it.height }) {
                    bottomContent()
                }
            }
        }
    }
}

@Composable
internal fun Transcript(
    state: TranscriptState,
    list: androidx.compose.foundation.lazy.LazyListState,
    bottomInset: androidx.compose.ui.unit.Dp,
    onLoadOlder: () -> Unit,
    questionForm: FormInfo?,
    reduceMotion: Boolean = false,
    followUi: FollowUi? = null,
) {
    val merged = remember(state.messages) { mergeAssistantSteps(withoutDuplicateInterruptedMarkers(state.messages)) }
    val items = remember(merged) { merged.asReversed() }
    val nextIds = remember(merged) { merged.zipWithNext().associate { (a, b) -> a.id to b.id } }
    val revertFrom = state.session?.revert?.messageID
    val reverted = remember(merged, revertFrom) { revertedIds(merged, revertFrom) }
    val latestAnswer =
        remember(merged, reverted) {
            merged.lastOrNull { it is dev.eightsix.opencode.core.model.AssistantMessage && it.id !in reverted }?.id
        }
    val switches = remember(state.messages) { modelSwitches(state.messages) }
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
    val newestId = state.messages.lastOrNull()?.id
    val questionId = questionForm?.id

    val thresholdPx = with(LocalDensity.current) { FOLLOW_THRESHOLD.roundToPx() }
    val atEnd by remember(list, thresholdPx) {
        derivedStateOf {
            list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset <= thresholdPx
        }
    }
    val scope = rememberCoroutineScope()
    val newestState = rememberUpdatedState(newestId)
    val questionState = rememberUpdatedState(questionId)
    val reduceMotionState = rememberUpdatedState(reduceMotion)
    // Saved with the list position, so coming back from another screen (or after process death) keeps the place
    // instead of treating the newest message as new and jumping to the end.
    var following by rememberSaveable { mutableStateOf(true) }
    var pendingNew by rememberSaveable { mutableIntStateOf(0) }
    var autoScrolling by remember { mutableStateOf(false) }
    var trackedNewest by rememberSaveable { mutableStateOf<String?>(null) }
    var trackedQuestion by rememberSaveable { mutableStateOf<String?>(null) }
    val latestScroll = remember { LatestScroll() }

    fun atEndNow() = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset <= thresholdPx

    fun scrollToLatest() {
        val generation = ++latestScroll.generation
        autoScrolling = true
        latestScroll.job?.cancel()
        latestScroll.job =
            scope.launch {
                try {
                    if (reduceMotionState.value) list.scrollToItem(0) else list.animateScrollToItem(0)
                } finally {
                    if (latestScroll.generation == generation && following && !atEndNow()) {
                        // Inserting or resizing the newest item can interrupt the animation before it reaches the end.
                        // Snap to the end instead of mistaking the interruption for the reader scrolling away.
                        list.requestScrollToItem(0)
                    }
                }
            }
    }

    // A finger on the list always wins: stop the automatic scroll so streaming text cannot pull the chat back down while
    // the reader scrolls up. Leaving the end then releases following; reaching the end again resumes it.
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect { interaction ->
            if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start) {
                latestScroll.generation++
                latestScroll.job?.cancel()
                autoScrolling = false
                following = false
            }
        }
    }

    LaunchedEffect(list, thresholdPx) {
        snapshotFlow {
            FollowSnapshot(
                newestId = newestState.value,
                questionId = questionState.value,
                atEnd = atEnd,
                autoScrolling = autoScrolling,
            )
        }.collect { snapshot ->
            val newestChanged = snapshot.newestId != null && snapshot.newestId != trackedNewest
            val questionChanged = snapshot.questionId != null && snapshot.questionId != trackedQuestion
            trackedNewest = snapshot.newestId
            trackedQuestion = snapshot.questionId
            if (following && (newestChanged || questionChanged)) {
                pendingNew = 0
                scrollToLatest()
            } else if (!following && newestChanged) {
                pendingNew += 1
            } else if (following && !snapshot.atEnd && !autoScrolling) {
                // Keyboard or composer resizes can move the viewport off the end without the reader scrolling.
                list.requestScrollToItem(0)
            }
            if (snapshot.atEnd) {
                following = true
                pendingNew = 0
                if (autoScrolling) autoScrolling = false
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().testTag("transcript"),
            state = list,
            reverseLayout = true,
            contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = bottomInset + 10.dp),
        ) {
            // The question itself takes the composer's place; the transcript only notes that the agent waits.
            questionForm?.let { form ->
                item(key = "question-" + form.id) { WorkingRow(label = stringResource(R.string.question_waiting)) }
            }
            if (state.isBusy && questionForm == null) item(key = "working") { WorkingRow() }
            // Spacing sits on each message, not between items, so a message that draws nothing adds no gap.
            items(items, key = { it.id }) { message ->
                val switched = switches[message.id]
                val row = @Composable {
                    MessageItem(
                        message,
                        Modifier.padding(vertical = 6.dp).then(if (message.id in reverted) Modifier.alpha(REVERTED_ALPHA) else Modifier),
                        nextIds[message.id],
                        message.id == latestAnswer,
                    )
                }
                if (switched == null) {
                    row()
                } else {
                    Column {
                        ModelSwitchDivider(switched)
                        row()
                    }
                }
            }
            if (state.loadingOlder) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        val jump = {
            following = true
            pendingNew = 0
            scrollToLatest()
        }
        if (followUi != null) {
            val visible = !atEnd && !autoScrolling
            androidx.compose.runtime.SideEffect {
                followUi.jumpVisible = visible
                followUi.pendingNew = pendingNew
                followUi.jump = jump
            }
        }
        dev.eightsix.opencode.core.ui.OcAnimatedVisibility(
            visible = followUi == null && !atEnd && !autoScrolling,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = bottomInset + 12.dp),
            enter =
                if (reduceMotion) {
                    fadeIn(tween(120))
                } else {
                    fadeIn(tween(160)) + slideInVertically(tween(200)) { height -> height / 2 }
                },
            exit =
                if (reduceMotion) {
                    fadeOut(tween(100))
                } else {
                    fadeOut(tween(120)) + slideOutVertically(tween(160)) { height -> height / 2 }
                },
        ) {
            JumpToLatestButton(newCount = pendingNew, onClick = jump)
        }
    }
}

@Composable
private fun JumpToLatestButton(
    newCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.session_jump_to_latest)
    val newLabel = if (newCount > 0) pluralStringResource(R.plurals.session_new_messages, newCount, newCount) else null
    Surface(
        onClick = onClick,
        modifier =
            modifier
                .semantics(mergeDescendants = true) {
                    contentDescription = label
                    role = Role.Button
                    if (newLabel != null) stateDescription = newLabel
                },
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        // Surface(onClick) keeps a 48dp touch target around the 32dp button.
        Row(
            Modifier
                .height(32.dp)
                .widthIn(min = 32.dp)
                .padding(horizontal = if (newLabel != null) 10.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            OcIcon(
                OcIcons.ArrowUpward,
                contentDescription = null,
                modifier = Modifier.size(18.dp).rotate(180f),
            )
            if (newLabel != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    newLabel,
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** The jump-to-latest state, lifted out of the transcript so the button sits in the chip row above the composer. */
@androidx.compose.runtime.Stable
internal class FollowUi {
    var jumpVisible by mutableStateOf(false)
    var pendingNew by mutableIntStateOf(0)
    var jump: () -> Unit = {}
}

private data class FollowSnapshot(
    val newestId: String?,
    val questionId: String?,
    val atEnd: Boolean,
    val autoScrolling: Boolean,
)

private class LatestScroll {
    var generation: Int = 0
    var job: Job? = null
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
                OcButton(
                    onClick = { onReply(request.id, "once") },
                    variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Filled,
                ) { Text(stringResource(R.string.session_permission_once)) }
                OcButton(
                    onClick = { onReply(request.id, "always") },
                    variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Outlined,
                ) { Text(stringResource(R.string.session_permission_always)) }
                OcButton(onClick = { onReply(request.id, "reject") }) { Text(stringResource(R.string.session_permission_reject)) }
            }
        }
    }
}

@Composable
internal fun Composer(
    state: TranscriptState,
    modelLabel: String,
    variantLabel: String?,
    providerId: String?,
    agentLabel: String?,
    onAgents: () -> Unit,
    onModels: () -> Unit,
    onSend: (String, List<dev.eightsix.opencode.core.network.PromptFileInput>) -> Unit,
    prefill: String?,
    onPrefillUse: () -> Unit,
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
    question: FormInfo? = null,
    onReplyQuestion: (String, kotlinx.serialization.json.JsonObject) -> Unit = { _, _ -> },
    onDismissQuestion: (String) -> Unit = {},
    reduceMotion: Boolean = false,
    enterToSend: Boolean = false,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val text = value.text
    val head = text.take(value.selection.end)
    val setText = { s: String -> value = TextFieldValue(s, TextRange(s.length)) }
    val fieldFocus =
        remember {
            androidx.compose.ui.focus
                .FocusRequester()
        }
    val currentOnPrefillUse by rememberUpdatedState(onPrefillUse)
    LaunchedEffect(prefill) {
        if (prefill != null) {
            setText(prefill)
            currentOnPrefillUse()
            runCatching { fieldFocus.requestFocus() }
        }
    }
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
    val mentionFiles =
        if (mention == null) {
            emptyList()
        } else {
            files.filter { it.path.contains(mention.substringAfterLast('/'), ignoreCase = true) }
        }
    val showMention = mention != null && mentionFiles.isNotEmpty()
    val showSlash = !showMention && query != null && slashMatches.isNotEmpty()
    val popupOpen = question == null && (showMention || showSlash)
    val currentOnPopup by rememberUpdatedState(onPopupChange)
    LaunchedEffect(popupOpen) { currentOnPopup(popupOpen) }
    Column {
        state.inbox.forEach { item ->
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
        val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val canSend = text.isNotBlank() || attachments.isNotEmpty()
        val submit = {
            if (canSend) {
                onSend(text, attachments)
                setText("")
                onAttachmentsChange(emptyList())
            }
        }
        val field: @Composable (Modifier) -> Unit = { m ->
            TextField(
                value = value,
                onValueChange = { value = it },
                modifier =
                    m
                        .focusRequester(fieldFocus)
                        .onPreviewKeyEvent { event ->
                            val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                            if (event.type == KeyEventType.KeyDown && enter &&
                                (event.isCtrlPressed || event.isMetaPressed || (enterToSend && !event.isShiftPressed))
                            ) {
                                submit()
                                true
                            } else {
                                false
                            }
                        },
                placeholder = {
                    Text(
                        stringResource(
                            if (state.isBusy) R.string.session_composer_hint_busy else R.string.session_composer_hint,
                        ),
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge,
                maxLines = if (landscape) 2 else MAX_LINES,
                keyboardOptions = KeyboardOptions(imeAction = if (enterToSend) ImeAction.Send else ImeAction.Default),
                keyboardActions = KeyboardActions(onSend = { submit() }),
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
            AttachButton(
                onPick = { onAttachmentsChange(attachments + it) },
                onTooLarge = onAttachTooLarge,
                modifier = Modifier.testTag("composer-attach"),
            )
        }
        val send: @Composable () -> Unit = {
            if (state.isBusy && text.isBlank()) {
                FilledIconButton(onClick = onStop, modifier = Modifier.size(COMPOSER_BUTTON).testTag("composer-send")) {
                    OcIcon(OcIcons.Stop, stringResource(R.string.session_stop))
                }
            } else {
                FilledIconButton(
                    modifier = Modifier.size(COMPOSER_BUTTON).testTag("composer-send"),
                    onClick = { submit() },
                    enabled = canSend,
                ) { OcIcon(OcIcons.ArrowUpward, stringResource(R.string.session_send)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        val backdrop = MaterialTheme.colorScheme.background
        Box(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    // Opaque from the composer's middle down, so the chat never shows in the gap under it.
                    drawRect(backdrop, topLeft = Offset(0f, size.height / 2), size = Size(size.width, size.height / 2))
                }.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        ) {
            if (popupOpen) {
                Box(Modifier.fillMaxWidth().height(0.dp)) {
                    SuggestionPopup {
                        val resetKey: Any? = if (showMention) mention else query
                        SuggestionList(resetKey) {
                            if (showMention) {
                                mentionFiles.forEach { f ->
                                    dev.eightsix.opencode.core.ui.OcRow(
                                        f.name,
                                        Modifier.clickable {
                                            val inserted = Mentions.insert(head, f.path)
                                            value = TextFieldValue(inserted + text.drop(head.length), TextRange(inserted.length))
                                        },
                                        supporting = f.path.takeIf { it != f.name },
                                        titleMaxLines = 1,
                                    )
                                }
                            } else {
                                slashMatches.forEach { cmd ->
                                    dev.eightsix.opencode.core.ui.OcRow(
                                        "/" + cmd.name,
                                        Modifier.clickable { setText("/" + cmd.name + " ") },
                                        supporting = cmd.description,
                                        titleMaxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Surface(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
            ) {
                // The composer morphs into the question: same surface, its height animates between the two contents.
                androidx.compose.animation.AnimatedContent(
                    targetState = question,
                    contentKey = { it?.id },
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(90)) togetherWith fadeOut(tween(90)) using
                                androidx.compose.animation.SizeTransform(clip = true) { _, _ -> snap() }
                        } else {
                            fadeIn(tween(MORPH_FADE_IN_MS, delayMillis = MORPH_FADE_OUT_MS)) togetherWith
                                fadeOut(tween(MORPH_FADE_OUT_MS)) using
                                androidx.compose.animation.SizeTransform(clip = true) { _, _ ->
                                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                }
                        }
                    },
                    label = "composer",
                ) { q ->
                    if (q != null) {
                        CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
                            QuestionCard(q, onSubmit = { onReplyQuestion(q.id, it) }, onDismiss = { onDismissQuestion(q.id) })
                        }
                        return@AnimatedContent
                    }
                    Column(Modifier.padding(bottom = 2.dp)) {
                        AttachmentStrip(
                            attachments,
                            onRemove = { index -> onAttachmentsChange(attachments.filterIndexed { i, _ -> i != index }) },
                        )
                        if (landscape) {
                            // One row: the keyboard leaves little height in landscape, and the text must stay visible.
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                attach()
                                field(Modifier.weight(1f))
                                AgentModelChips(
                                    agentLabel = agentLabel,
                                    modelLabel = modelLabel,
                                    variantLabel = variantLabel,
                                    providerId = providerId,
                                    onAgents = onAgents,
                                    onModels = onModels,
                                    modelModifier = Modifier.widthIn(max = 200.dp),
                                )
                                send()
                            }
                        } else {
                            field(Modifier.fillMaxWidth())
                            Row(
                                Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    attach()
                                    AgentModelChips(
                                        agentLabel = agentLabel,
                                        modelLabel = modelLabel,
                                        variantLabel = variantLabel,
                                        providerId = providerId,
                                        onAgents = onAgents,
                                        onModels = onModels,
                                        modifier = Modifier.weight(1f),
                                        modelModifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                send()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopupScrim(visible: Boolean) {
    dev.eightsix.opencode.core.ui.OcAnimatedVisibility(visible = visible, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA)))
    }
}

@Composable
private fun SuggestionPopup(content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    val density = LocalDensity.current
    val gap = with(density) { 8.dp.roundToPx() }
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    Popup(
        alignment = Alignment.BottomCenter,
        offset = IntOffset(0, -gap),
        properties = PopupProperties(focusable = false),
    ) {
        dev.eightsix.opencode.core.ui.OcAnimatedVisibility(
            visibleState = visibleState,
            enter =
                if (reduce) {
                    fadeIn(tween(120))
                } else {
                    fadeIn(tween(120)) + slideInVertically(tween(180)) { it / 4 }
                },
            exit = fadeOut(tween(100)),
        ) {
            content()
        }
    }
}

@Composable
private fun SuggestionList(
    resetKey: Any?,
    content: @Composable () -> Unit,
) {
    val config = LocalConfiguration.current
    val width = minOf(config.screenWidthDp.dp - 32.dp, 560.dp)
    val maxHeight = minOf(280.dp, config.screenHeightDp.dp * SUGGESTION_MAX_SCREEN_FRACTION)
    Surface(
        Modifier.widthIn(min = width, max = width).heightIn(max = maxHeight),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) { androidx.compose.runtime.key(resetKey) { Column(Modifier.verticalScroll(rememberScrollState())) { content() } } }
}

private val FOLLOW_THRESHOLD = 48.dp
private const val WIDE_COMPOSER_DP = 600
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
    dev.eightsix.opencode.core.ui.OcConfirmDialog(
        stringResource(R.string.session_rename),
        "",
        stringResource(R.string.session_rename_save),
        onConfirm = { onConfirm(title) },
        onDismiss = onDismiss,
        confirmEnabled = title.isNotBlank(),
    ) {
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
    }
}

@Composable
private fun RevertBar(
    messages: Int,
    files: Int,
    onRestore: () -> Unit,
    onApply: () -> Unit,
) {
    val text =
        buildList {
            add(pluralStringResource(R.plurals.revert_messages, messages, messages))
            if (files > 0) add(pluralStringResource(R.plurals.revert_files, files, files))
        }.joinToString(" · ")
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.typography.labelLarge)
            OcButton(onClick = onRestore) { Text(stringResource(R.string.revert_restore)) }
            OcButton(onClick = onApply) { Text(stringResource(R.string.revert_apply)) }
        }
    }
}

/** "deepseek-v4.1-flash-free" becomes "Deepseek V4.1 Flash Free" until the real name is known. */
internal fun modelLabel(id: String): String =
    id
        .split('-', '_')
        .filter {
            it.isNotEmpty() && !it.equals("free", ignoreCase = true)
        }.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

@Composable
private fun AgentModelChips(
    agentLabel: String?,
    modelLabel: String,
    variantLabel: String?,
    providerId: String?,
    onAgents: () -> Unit,
    onModels: () -> Unit,
    modifier: Modifier = Modifier,
    modelModifier: Modifier = Modifier,
) {
    val agentShape = if (agentLabel != null) ButtonGroupDefaults.connectedLeadingButtonShape else CircleShape
    val modelShape = if (agentLabel != null) ButtonGroupDefaults.connectedTrailingButtonShape else CircleShape
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        if (agentLabel != null) {
            AgentChip(agentLabel, onAgents, agentShape)
        }
        ModelChip(modelLabel, variantLabel, providerId, onModels, modelShape, modelModifier)
    }
}

@Composable
private fun ModelChip(
    label: String,
    variant: String?,
    providerId: String?,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(COMPOSER_CHIP).testTag("composer-model"),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        // Phones keep the name readable: no provider badge and no "Free" suffix (the model sheet shows both).
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= WIDE_COMPOSER_DP
        Row(
            Modifier.fillMaxHeight().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (providerId != null && wide) {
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
            if (variant != null) {
                Text(
                    variant,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/** The active agent chip; opens its own drawer. */
@Composable
private fun AgentChip(
    label: String,
    onClick: () -> Unit,
    shape: Shape,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(COMPOSER_CHIP).testTag("composer-agent"),
        shape = shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= WIDE_COMPOSER_DP) {
                OcIcon(OcIcons.SmartToy, null, Modifier.size(18.dp))
            }
            Text(label.replaceFirstChar { it.uppercase() }, maxLines = 1, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private val COMPOSER_CHIP = 36.dp
internal val COMPOSER_BUTTON = 36.dp

private const val MORPH_FADE_OUT_MS = 90
private const val MORPH_FADE_IN_MS = 210
