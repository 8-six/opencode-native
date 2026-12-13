package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.PtyInfo
import dev.eightsix.opencode.core.model.ShellInfo
import dev.eightsix.opencode.core.ui.OcEmptyState
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.userMessage

private const val CHAR_WIDTH_DP = 7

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
            TopAppBar(
                title = {
                    Text(state.openPty?.title ?: state.openShell?.command ?: stringResource(R.string.terminal_title), maxLines = 1)
                },
                navigationIcon = {
                    IconButton(onClick = { if (open) viewModel.closeOpen() else onBack() }) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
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
        Column(Modifier.fillMaxSize().padding(padding)) {
            state.error?.let {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(it.userMessage(), Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::dismissError) { Text(stringResource(R.string.form_dismiss)) }
                }
            }
            when {
                state.openPty != null -> {
                    TerminalView(state.connected, state.output, viewModel::input, viewModel::resize)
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
        AlertDialog(
            onDismissRequest = { running = false },
            title = { Text(stringResource(R.string.shell_run)) },
            text = {
                OutlinedTextField(command, { command = it }, label = { Text(stringResource(R.string.shell_command)) }, singleLine = true)
            },
            confirmButton = {
                TextButton(
                    enabled = command.isNotBlank(),
                    onClick = {
                        running = false
                        viewModel.runShell(command.trim())
                    },
                ) { Text(stringResource(R.string.shell_run)) }
            },
            dismissButton = { TextButton(onClick = { running = false }) { Text(stringResource(R.string.form_dismiss)) } },
        )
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
                ListItem(
                    headlineContent = { Text(pty.title.ifBlank { pty.command }) },
                    supportingContent = { Text("${pty.command} · ${pty.status}${pty.exitCode?.let { " ($it)" }.orEmpty()}", maxLines = 1) },
                    trailingContent = {
                        IconButton(onClick = { menu = true }) { OcIcon(OcIcons.MoreVert, stringResource(R.string.session_menu)) }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.session_rename)) },
                                onClick = {
                                    menu = false
                                    renaming = pty
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_close)) },
                                onClick = {
                                    menu = false
                                    onClose(pty)
                                },
                            )
                        }
                    },
                    modifier = Modifier.clickableRow { onOpen(pty) },
                )
            }
        }
    }
    renaming?.let { pty ->
        var title by remember(pty.id) { mutableStateOf(pty.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.session_rename)) },
            text = { OutlinedTextField(title, { title = it }, singleLine = true) },
            confirmButton = {
                TextButton(
                    enabled = title.isNotBlank(),
                    onClick = {
                        onRename(pty, title.trim())
                        renaming = null
                    },
                ) { Text(stringResource(R.string.session_rename)) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.form_dismiss)) } },
        )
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
                ListItem(
                    headlineContent = { Text("$ ${shell.command}", fontFamily = FontFamily.Monospace, maxLines = 1) },
                    supportingContent = { Text("${shell.cwd} · ${shell.status}", maxLines = 1) },
                    trailingContent = {
                        if (shell.status == "running") {
                            IconButton(onClick = { onKill(shell) }) { OcIcon(OcIcons.Close, stringResource(R.string.shell_kill)) }
                        }
                    },
                    modifier = Modifier.clickableRow { onOpen(shell) },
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
                ListItem(
                    headlineContent = { Text(job.title.ifBlank { job.id }, maxLines = 1) },
                    supportingContent = { Text("${job.kind} · ${job.status}") },
                    trailingContent = {
                        if (job.status == "running") {
                            IconButton(onClick = { onCancel(job) }) { OcIcon(OcIcons.Close, stringResource(R.string.job_cancel)) }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun OutputView(output: String) {
    val scroll = rememberScrollState()
    LaunchedEffect(output) { scroll.animateScrollTo(scroll.maxValue) }
    Text(
        output,
        Modifier.fillMaxSize().verticalScroll(scroll).padding(12.dp),
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
    )
}

private val ExtraKeys =
    listOf(
        "Esc" to "\u001B",
        "Tab" to "\t",
        "Ctrl-C" to "\u0003",
        "Ctrl-D" to "\u0004",
        "↑" to "\u001B[A",
        "↓" to "\u001B[B",
        "←" to "\u001B[D",
        "→" to "\u001B[C",
    )

@Composable
private fun TerminalView(
    connected: Boolean,
    output: String,
    onInput: (String) -> Unit,
    onResize: (Int) -> Unit,
) {
    var line by remember { mutableStateOf("") }
    val currentResize by rememberUpdatedState(onResize)
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val cols = (maxWidth.value / CHAR_WIDTH_DP).toInt().coerceAtLeast(20)
        LaunchedEffect(cols, connected) { if (connected) currentResize(cols) }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { OutputView(output) }
            if (!connected) {
                Text(
                    stringResource(R.string.terminal_connecting),
                    Modifier.padding(horizontal = 12.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExtraKeys.forEach { (label, seq) -> FilledTonalButton(onClick = { onInput(seq) }) { Text(label) } }
            }
            Row(
                Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    line,
                    { line = it },
                    Modifier.weight(1f),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions =
                        KeyboardActions(
                            onSend = {
                                onInput(line + "\r")
                                line = ""
                            },
                        ),
                )
                Button(onClick = {
                    onInput(line + "\r")
                    line = ""
                }) { Text(stringResource(R.string.terminal_send)) }
            }
        }
    }
}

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
