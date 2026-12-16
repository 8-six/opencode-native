package dev.eightsix.opencode.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.model.McpServer
import dev.eightsix.opencode.core.ui.LocalDrawerController
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcButtonGroup
import dev.eightsix.opencode.core.ui.OcButtonGroupOption
import dev.eightsix.opencode.core.ui.OcConfirmDialog
import dev.eightsix.opencode.core.ui.OcDrawerMenu
import dev.eightsix.opencode.core.ui.OcEmptyState
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcRow
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.userMessage
import dev.eightsix.opencode.core.ui.R as UiR

@Composable
fun McpScreen(
    serverId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: McpViewModel = hiltViewModel<McpViewModel, McpViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    McpContent(
        state = state,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onConnect = viewModel::connect,
        onDisconnect = viewModel::disconnect,
        onAdd = viewModel::add,
        onRemove = viewModel::remove,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun McpContent(
    state: McpUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onConnect: (String) -> Unit,
    onDisconnect: (String) -> Unit,
    onAdd: (String, Boolean, String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var adding by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        topBar = {
            OcTopBar(
                title = { Text(stringResource(R.string.mcp_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { OcIcon(OcIcons.ArrowBack, stringResource(UiR.string.action_back)) }
                },
                actions = {
                    LocalDrawerController.current?.let { OcDrawerMenu(it) }
                    dev.eightsix.opencode.core.ui
                        .RefreshButton(onClick = onRefresh, description = stringResource(R.string.mcp_refresh), loading = state.loading)
                },
            )
        },
        floatingActionButton = {
            if (state.servers.isNotEmpty()) {
                FloatingActionButton(onClick = { adding = true }) { OcIcon(OcIcons.Add, stringResource(R.string.mcp_add)) }
            }
        },
    ) { padding ->
        if (adding) {
            AddMcpDialog(onAdd = { n, r, t -> onAdd(n, r, t) }, onDismiss = { adding = false })
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
        ) {
            if (state.error != null || state.servers.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when {
                            state.error != null -> {
                                dev.eightsix.opencode.core.ui.OcErrorCard(
                                    state.error.userMessage(),
                                    actions = { OcButton(onClick = onRefresh) { Text(stringResource(UiR.string.action_retry)) } },
                                )
                            }

                            state.loading -> {
                                LoadingIndicator()
                            }

                            else -> {
                                OcEmptyState(
                                    OcIcons.Hub,
                                    stringResource(R.string.mcp_empty),
                                    actionLabel = stringResource(R.string.mcp_add),
                                    onAction = { adding = true },
                                )
                            }
                        }
                    }
                }
            }
            items(state.servers, key = { it.name }) { server ->
                McpServerItem(
                    server = server,
                    enabled = !state.loading,
                    onToggle = { connected ->
                        if (connected) onConnect(server.name) else onDisconnect(server.name)
                    },
                    onRemove = { onRemove(server.name) },
                )
            }
        }
    }
}

@Composable
private fun McpServerItem(
    server: McpServer,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = server.status
    val statusLabel =
        when (status.type) {
            "connected" -> R.string.mcp_status_connected
            "pending" -> R.string.mcp_status_pending
            "disabled" -> R.string.mcp_status_disabled
            "failed" -> R.string.mcp_status_failed
            "needs_auth" -> R.string.mcp_status_needs_auth
            else -> R.string.mcp_status_unknown
        }
    val switchLabel = stringResource(R.string.mcp_connection_switch, server.name)
    val toolCount = status.tools?.let { pluralStringResource(R.plurals.mcp_tool_count, it, it) }
    OcRow(
        server.name,
        modifier,
        supporting = listOfNotNull(stringResource(statusLabel), toolCount).joinToString(" · "),
        titleMaxLines = 1,
        supportingMaxLines = 1,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRemove, enabled = enabled) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.error,
                    ) { OcIcon(OcIcons.Delete, stringResource(R.string.mcp_remove)) }
                }
                Switch(
                    checked = status.type == "connected",
                    onCheckedChange = onToggle,
                    enabled = enabled,
                    modifier = Modifier.semantics { contentDescription = switchLabel },
                )
            }
        },
    )
}

@Composable
private fun AddMcpDialog(
    onAdd: (String, Boolean, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf(true) }
    var target by remember { mutableStateOf("") }
    OcConfirmDialog(
        title = stringResource(R.string.mcp_add),
        body = "",
        confirmLabel = stringResource(R.string.mcp_add),
        onConfirm = {
            onAdd(name.trim(), remote, target.trim())
            onDismiss()
        },
        onDismiss = onDismiss,
        confirmEnabled = name.isNotBlank() && target.isNotBlank(),
        dismissLabel = stringResource(R.string.integration_dismiss),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                name,
                { name = it },
                label = { Text(stringResource(R.string.mcp_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            OcButtonGroup(
                options =
                    listOf(
                        OcButtonGroupOption(true, stringResource(R.string.mcp_remote)),
                        OcButtonGroupOption(false, stringResource(R.string.mcp_local)),
                    ),
                selected = remote,
                onSelect = { remote = it },
            )
            OutlinedTextField(
                target,
                { target = it },
                label = { Text(stringResource(if (remote) R.string.mcp_url else R.string.mcp_command)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
        }
    }
}
