package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.data.terminal.AnsiText
import dev.eightsix.opencode.core.data.terminal.TermAttr
import dev.eightsix.opencode.core.data.terminal.TermSnapshot
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.PtyInfo
import dev.eightsix.opencode.core.model.ShellInfo
import dev.eightsix.opencode.core.ui.LocalDrawerController
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcDrawerMenu
import dev.eightsix.opencode.core.ui.OcEmptyState
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcMenu
import dev.eightsix.opencode.core.ui.OcMenuGroup
import dev.eightsix.opencode.core.ui.OcMenuItem
import dev.eightsix.opencode.core.ui.OcToggleChip
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.userMessage

/** Terminals and shells of a session's project (07 §5, §6). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    serverId: String,
    sessionId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TerminalViewModel =
        hiltViewModel<TerminalViewModel, TerminalViewModel.Factory>(creationCallback = { it.create(serverId, sessionId) }),
) {
    val state by viewModel.state.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    val open = state.openPty != null || state.openShell != null
    Scaffold(
        modifier = modifier,
        topBar = {
            OcTopBar(
                title = {
                    Text(
                        state.openPty?.title ?: state.openShell?.command ?: stringResource(R.string.terminal_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (open) viewModel.closeOpen() else onBack() }) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
                actions = {
                    LocalDrawerController.current?.let { OcDrawerMenu(it) }
                },
            )
        },
        floatingActionButton = {
            if (!open && ((tab == 0 && state.ptys.isNotEmpty()) || (tab == 1 && state.shells.isNotEmpty()))) {
                FloatingActionButton(onClick = { if (tab == 0) viewModel.newTerminal() else running = true }) {
                    OcIcon(OcIcons.Add, stringResource(if (tab == 0) R.string.terminal_new else R.string.shell_run))
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            state.error?.let {
                dev.eightsix.opencode.core.ui.OcErrorCard(
                    it.userMessage(),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    actions = { OcButton(onClick = viewModel::dismissError) { Text(stringResource(R.string.form_dismiss)) } },
                )
            }
            when {
                state.openPty != null -> {
                    TerminalView(state.connected, state.term, viewModel::input, viewModel::resize)
                }

                state.openShell != null -> {
                    OutputView(state.output)
                }

                else -> {
                    SecondaryTabRow(selectedTabIndex = tab) {
                        Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.terminal_tab)) })
                        Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.shells_tab)) })
                        Tab(tab == 2, { tab = 2 }, text = { Text(stringResource(R.string.jobs_tab)) })
                    }
                    when (tab) {
                        0 -> {
                            PtyList(
                                state.ptys,
                                viewModel::openTerminal,
                                viewModel::renameTerminal,
                                viewModel::closeTerminal,
                                viewModel::newTerminal,
                            )
                        }

                        1 -> {
                            ShellList(state.shells, viewModel::openShell, viewModel::killShell) { running = true }
                        }

                        else -> {
                            JobList(state.jobs, viewModel::cancelJob)
                        }
                    }
                }
            }
        }
    }
    if (running) {
        var command by remember { mutableStateOf("") }
        dev.eightsix.opencode.core.ui.OcConfirmDialog(
            stringResource(R.string.shell_run),
            "",
            stringResource(R.string.shell_run),
            onConfirm = {
                running = false
                viewModel.runShell(command.trim())
            },
            onDismiss = { running = false },
            confirmEnabled = command.isNotBlank(),
            dismissLabel = stringResource(R.string.form_dismiss),
        ) {
            OutlinedTextField(command, { command = it }, label = { Text(stringResource(R.string.shell_command)) }, singleLine = true)
        }
    }
}

@Composable
private fun PtyList(
    ptys: List<PtyInfo>,
    onOpen: (PtyInfo) -> Unit,
    onRename: (PtyInfo, String) -> Unit,
    onClose: (PtyInfo) -> Unit,
    onNew: () -> Unit,
) {
    var renaming by remember { mutableStateOf<PtyInfo?>(null) }
    Column {
        if (ptys.isEmpty()) {
            EmptyHint(
                OcIcons.Terminal,
                stringResource(R.string.terminal_empty),
                stringResource(R.string.terminal_new),
                onNew,
            )
        }
        LazyColumn {
            items(ptys, key = { it.id }) { pty ->
                var menu by remember { mutableStateOf(false) }
                dev.eightsix.opencode.core.ui.OcRow(
                    pty.title.ifBlank { pty.command },
                    Modifier.clickableRow { onOpen(pty) },
                    supporting = "${pty.command} · ${pty.status}${pty.exitCode?.let { " ($it)" }.orEmpty()}",
                    titleMaxLines = 1,
                    supportingMaxLines = 1,
                    trailing = {
                        IconButton(onClick = { menu = true }) { OcIcon(OcIcons.MoreVert, stringResource(R.string.session_menu)) }
                        OcMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            OcMenuGroup {
                                OcMenuItem(
                                    stringResource(R.string.session_rename),
                                    onClick = {
                                        menu = false
                                        renaming = pty
                                    },
                                    icon = OcIcons.Edit,
                                )
                            }
                            OcMenuGroup {
                                OcMenuItem(
                                    stringResource(R.string.terminal_close),
                                    onClick = {
                                        menu = false
                                        onClose(pty)
                                    },
                                    icon = OcIcons.Close,
                                    destructive = true,
                                )
                            }
                        }
                    },
                )
            }
        }
    }
    renaming?.let { pty ->
        var title by remember(pty.id) { mutableStateOf(pty.title) }
        dev.eightsix.opencode.core.ui.OcConfirmDialog(
            stringResource(R.string.session_rename),
            "",
            stringResource(R.string.session_rename),
            onConfirm = {
                onRename(pty, title.trim())
                renaming = null
            },
            onDismiss = { renaming = null },
            confirmEnabled = title.isNotBlank(),
            dismissLabel = stringResource(R.string.form_dismiss),
        ) {
            OutlinedTextField(title, { title = it }, singleLine = true)
        }
    }
}

@Composable
private fun ShellList(
    shells: List<ShellInfo>,
    onOpen: (ShellInfo) -> Unit,
    onKill: (ShellInfo) -> Unit,
    onRun: () -> Unit,
) {
    Column {
        if (shells.isEmpty()) EmptyHint(OcIcons.Code, stringResource(R.string.shells_empty), stringResource(R.string.shell_run), onRun)
        LazyColumn {
            items(shells, key = { it.id }) { shell ->
                dev.eightsix.opencode.core.ui.OcRow(
                    "$ ${shell.command}",
                    Modifier.clickableRow { onOpen(shell) },
                    supporting = "${shell.cwd} · ${shell.status}",
                    trailing = {
                        if (shell.status == "running") {
                            androidx.compose.material3.FilledTonalIconButton(onClick = { onKill(shell) }) {
                                OcIcon(OcIcons.Close, stringResource(R.string.shell_kill))
                            }
                        }
                    },
                    titleMaxLines = 1,
                    supportingMaxLines = 1,
                    titleFont =
                        dev.eightsix.opencode.core.ui
                            .ocMonoFamily(),
                )
            }
        }
    }
}

@Composable
private fun JobList(
    jobs: List<JobRow>,
    onCancel: (JobRow) -> Unit,
) {
    Column {
        if (jobs.isEmpty()) EmptyHint(OcIcons.Schedule, stringResource(R.string.jobs_empty), null, null)
        LazyColumn {
            items(jobs, key = { it.id }) { job ->
                dev.eightsix.opencode.core.ui.OcRow(
                    job.title.ifBlank { job.id },
                    supporting = "${job.kind} · ${job.status}",
                    trailing = {
                        if (job.status == "running") {
                            androidx.compose.material3.FilledTonalIconButton(onClick = { onCancel(job) }) {
                                OcIcon(OcIcons.Close, stringResource(R.string.job_cancel))
                            }
                        }
                    },
                    titleMaxLines = 1,
                    supportingMaxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun OutputView(raw: String) {
    val output = remember(raw) { AnsiText.render(raw) }
    val scroll = rememberScrollState()
    LaunchedEffect(output) { scroll.animateScrollTo(scroll.maxValue) }
    Text(
        output,
        Modifier.fillMaxSize().verticalScroll(scroll).padding(12.dp),
        fontFamily =
            dev.eightsix.opencode.core.ui
                .ocMonoFamily(),
        style = MaterialTheme.typography.bodySmall,
    )
}

private val FONT = 12.sp
private val LINE = 16.sp

private fun key(
    label: String,
    seq: String,
    appSeq: String? = null,
) = Triple(label, seq, appSeq)

private val ExtraKeys =
    listOf(
        key("Esc", "\u001B"),
        key("Tab", "\t"),
        key("↑", "\u001B[A", "\u001BOA"),
        key("↓", "\u001B[B", "\u001BOB"),
        key("←", "\u001B[D", "\u001BOD"),
        key("→", "\u001B[C", "\u001BOC"),
        key("Home", "\u001B[H", "\u001BOH"),
        key("End", "\u001B[F", "\u001BOF"),
        key("PgUp", "\u001B[5~"),
        key("PgDn", "\u001B[6~"),
        key("|", "|"),
        key("~", "~"),
        key("/", "/"),
        key("-", "-"),
    )

/** Builds the coloured text of one terminal line. Default colours follow the Material theme. */
private fun termText(
    line: dev.eightsix.opencode.core.data.terminal.TermLine,
    defFg: Color,
    defBg: Color,
): AnnotatedString =
    buildAnnotatedString {
        for (run in line.runs) {
            val inverse = run.attr and TermAttr.INVERSE != 0
            var fg = if (run.fg == 0) defFg else Color(run.fg)
            var bg = if (run.bg == 0) Color.Unspecified else Color(run.bg)
            if (inverse) {
                val f = fg
                fg = if (bg == Color.Unspecified) defBg else bg
                bg = f
            }
            if (run.attr and TermAttr.DIM != 0) fg = fg.copy(alpha = 0.6f)
            pushStyle(
                SpanStyle(
                    color = fg,
                    background = bg,
                    fontWeight = if (run.attr and TermAttr.BOLD != 0) FontWeight.Bold else null,
                    fontStyle = if (run.attr and TermAttr.ITALIC != 0) FontStyle.Italic else null,
                    textDecoration =
                        when {
                            run.attr and TermAttr.UNDERLINE != 0 -> TextDecoration.Underline
                            run.attr and TermAttr.STRIKE != 0 -> TextDecoration.LineThrough
                            else -> null
                        },
                ),
            )
            append(run.text)
            pop()
        }
    }

@Composable
private fun TerminalView(
    connected: Boolean,
    term: TermSnapshot,
    onInput: (String) -> Unit,
    onResize: (Int, Int) -> Unit,
) {
    val currentResize by rememberUpdatedState(onResize)
    val currentInput by rememberUpdatedState(onInput)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style =
        TextStyle(
            fontFamily =
                dev.eightsix.opencode.core.ui
                    .ocMonoFamily(),
            fontSize = FONT,
            lineHeight = LINE,
        )
    val cell = remember(style) { measurer.measure("W".repeat(20), style).size.width / 20f }
    val lineDp = with(density) { LINE.toDp() }
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var ctrl by remember { mutableStateOf(false) }
    var follow by remember { mutableStateOf(true) }
    val fg = MaterialTheme.colorScheme.onSurface
    val bgColor = MaterialTheme.colorScheme.surface
    val send: (String) -> Unit = { text ->
        if (ctrl && text.length == 1 && text[0].isLetter()) {
            currentInput(((text[0].uppercaseChar().code) - '@'.code).toChar().toString())
            ctrl = false
        } else {
            currentInput(text)
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { if (!it) follow = !listState.canScrollForward }
    }
    LaunchedEffect(term.version) {
        if (follow && term.lines.isNotEmpty()) listState.scrollToItem(term.lines.lastIndex)
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(bgColor)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    focus.requestFocus()
                    keyboard?.show()
                },
        ) {
            val widthPx = with(density) { (maxWidth - 16.dp).toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val cols = (widthPx / cell).toInt().coerceAtLeast(20)
            val rows = (heightPx / with(density) { LINE.toPx() }).toInt().coerceAtLeast(5)
            LaunchedEffect(cols, rows, connected) { if (connected) currentResize(cols, rows) }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp), state = listState) {
                items(term.lines.size) { n ->
                    Text(
                        termText(term.lines[n], fg, bgColor),
                        Modifier.fillMaxWidth().height(lineDp),
                        style = style,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (!connected) {
                Text(
                    stringResource(R.string.terminal_connecting),
                    Modifier.align(Alignment.TopEnd).padding(8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            var field by remember { mutableStateOf(TextFieldValue(SENTINEL, TextRange(SENTINEL.length))) }
            BasicTextField(
                value = field,
                onValueChange = { next ->
                    // The IME may resend text it is still composing, so send only what changed.
                    val prev = field.text
                    var k = 0
                    while (k < prev.length && k < next.text.length && prev[k] == next.text[k]) k++
                    val removed = prev.length - k
                    if (removed > 0) send("\u007F".repeat(removed))
                    val added = next.text.substring(k)
                    if (added.isNotEmpty()) send(added.replace('\n', '\r'))
                    field =
                        if (next.text.isEmpty() || (next.composition == null && next.text.length > MAX_FIELD)) {
                            TextFieldValue(SENTINEL, TextRange(SENTINEL.length))
                        } else {
                            next
                        }
                },
                modifier =
                    Modifier
                        .size(1.dp)
                        .alpha(0f)
                        .focusRequester(focus)
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val seq =
                                when (e.key) {
                                    Key.Enter -> "\r"
                                    Key.Backspace -> "\u007F"
                                    Key.Tab -> "\t"
                                    Key.Escape -> "\u001B"
                                    Key.DirectionUp -> if (term.appCursor) "\u001BOA" else "\u001B[A"
                                    Key.DirectionDown -> if (term.appCursor) "\u001BOB" else "\u001B[B"
                                    Key.DirectionRight -> if (term.appCursor) "\u001BOC" else "\u001B[C"
                                    Key.DirectionLeft -> if (term.appCursor) "\u001BOD" else "\u001B[D"
                                    else -> null
                                }
                            if (seq != null) {
                                send(seq)
                                true
                            } else if (e.isCtrlPressed && e.utf16CodePoint in 'a'.code..'z'.code) {
                                currentInput((e.utf16CodePoint - 'a'.code + 1).toChar().toString())
                                true
                            } else {
                                false
                            }
                        },
                keyboardOptions =
                    KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.None,
                    ),
                cursorBrush = SolidColor(Color.Transparent),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OcToggleChip(checked = ctrl, onCheckedChange = { ctrl = it }, label = stringResource(R.string.terminal_ctrl))
            ExtraKeys.forEach { (label, seq, app) ->
                OcButton(
                    onClick = { currentInput(if (term.appCursor && app != null) app else seq) },
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) { Text(label) }
            }
        }
    }
}

private const val SENTINEL = "\u00B7"
private const val MAX_FIELD = 32

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.then(Modifier.clickable(onClick = onClick))

@Composable
private fun EmptyHint(
    icon: Int,
    text: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    OcEmptyState(icon, text, Modifier.padding(top = 48.dp), actionLabel, onAction)
}
