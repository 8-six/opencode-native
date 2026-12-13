package dev.eightsix.opencode.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.IntegrationInfo
import dev.eightsix.opencode.core.model.IntegrationMethod
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.userMessage

/** What the server has configured: providers, integrations, plugins and saved permission rules. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerSettingsScreen(
    serverId: String,
    onBack: () -> Unit,
    onOpenMcp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerSettingsViewModel =
        hiltViewModel<ServerSettingsViewModel, ServerSettingsViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var connecting by remember { mutableStateOf<IntegrationInfo?>(null) }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.server_settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            ConnectDialogs(
                connecting,
                state,
                ConnectActions(
                    onClose = { connecting = null },
                    onDismissError = viewModel::dismissConnectError,
                    onCancel = viewModel::cancelAttempt,
                    onComplete = viewModel::completeOauth,
                    onKey = viewModel::connectKey,
                    onMethod = viewModel::connectMethod,
                ),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                if (state.failed) {
                    item {
                        TextButton(onClick = viewModel::refresh) { Text(stringResource(R.string.server_settings_partial)) }
                    }
                }
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.mcp_title)) },
                        leadingContent = { OcIcon(OcIcons.Hub, null) },
                        trailingContent = { OcIcon(OcIcons.ChevronRight, null) },
                        modifier = Modifier.clickable(onClick = onOpenMcp),
                    )
                }
                section(R.string.server_settings_providers)
                items(state.providers, key = { "p" + it.id }) { p ->
                    ListItem(
                        headlineContent = { Text(p.name) },
                        supportingContent = { Text(p.activation) },
                        leadingContent = { OcIcon(OcIcons.SmartToy, null) },
                    )
                }
                section(R.string.server_settings_integrations)
                items(state.integrations.sortedByDescending { it.connections.isNotEmpty() }, key = { "i" + it.id }) { i ->
                    ListItem(
                        headlineContent = { Text(i.name) },
                        leadingContent = { OcIcon(if (i.connections.isEmpty()) OcIcons.LockOpen else OcIcons.Key, null) },
                        supportingContent = {
                            Text(pluralStringResource(R.plurals.server_settings_connections, i.connections.size, i.connections.size))
                        },
                        trailingContent = {
                            if (i.methods.any { it.type != "env" }) {
                                TextButton(onClick = { connecting = i }) { Text(stringResource(R.string.integration_connect)) }
                            }
                        },
                    )
                }
                section(R.string.server_settings_plugins)
                items(state.plugins, key = { "g" + it.id }) { p ->
                    ListItem(headlineContent = { Text(p.id) }, leadingContent = { OcIcon(OcIcons.Extension, null) })
                }
                section(R.string.server_settings_saved)
                items(state.saved, key = { "s" + it.id }) { s ->
                    ListItem(
                        headlineContent = { Text(s.action) },
                        leadingContent = { OcIcon(OcIcons.Shield, null) },
                        supportingContent = { Text(s.resource, maxLines = 2) },
                        trailingContent = {
                            IconButton(onClick = { viewModel.removeSaved(s.id) }) {
                                OcIcon(OcIcons.Delete, stringResource(R.string.server_settings_remove))
                            }
                        },
                    )
                }
            }
        }
    }
}

private class ConnectActions(
    val onClose: () -> Unit,
    val onDismissError: () -> Unit,
    val onCancel: () -> Unit,
    val onComplete: (String?) -> Unit,
    val onKey: (String, String) -> Unit,
    val onMethod: (String, IntegrationMethod) -> Unit,
)

@Composable
private fun ConnectDialogs(
    connecting: IntegrationInfo?,
    state: ServerSettingsState,
    actions: ConnectActions,
) {
    val onClose = actions.onClose
    val uriHandler = LocalUriHandler.current
    state.connectError?.let {
        AlertDialog(
            onDismissRequest = actions.onDismissError,
            text = { Text(it.userMessage()) },
            confirmButton = { TextButton(onClick = actions.onDismissError) { Text(stringResource(R.string.integration_dismiss)) } },
        )
    }
    val attempt = state.attempt
    if (attempt != null) {
        var code by remember(attempt.attemptId) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = actions.onCancel,
            title = { Text(stringResource(R.string.integration_signing_in)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    attempt.instructions?.let { Text(it) }
                    attempt.url?.let { url ->
                        TextButton(onClick = { uriHandler.openUri(url) }) { Text(stringResource(R.string.integration_open)) }
                    }
                    if (attempt.needsCode) {
                        OutlinedTextField(
                            code,
                            { code = it },
                            label = { Text(stringResource(R.string.integration_code)) },
                        )
                    }
                    Text(attempt.message ?: attempt.status, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                if (attempt.needsCode) {
                    TextButton(enabled = code.isNotBlank(), onClick = { actions.onComplete(code.trim()) }) {
                        Text(stringResource(R.string.integration_submit))
                    }
                }
            },
            dismissButton = { TextButton(onClick = actions.onCancel) { Text(stringResource(R.string.integration_dismiss)) } },
        )
    } else if (connecting != null) {
        var key by remember(connecting.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text(connecting.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    connecting.methods.filter { it.type == "key" }.forEach { _ ->
                        OutlinedTextField(
                            key,
                            { key = it },
                            label = { Text(stringResource(R.string.integration_key)) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                        )
                        TextButton(
                            enabled = key.isNotBlank(),
                            onClick = {
                                actions.onKey(connecting.id, key.trim())
                                onClose()
                            },
                        ) { Text(stringResource(R.string.integration_save_key)) }
                    }
                    connecting.methods.filter { it.type != "key" && it.type != "env" && it.id != null }.forEach { method ->
                        TextButton(onClick = {
                            actions.onMethod(connecting.id, method)
                            onClose()
                        }) { Text(method.label ?: method.type) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.integration_dismiss)) } },
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(title: Int) {
    item(key = "h" + title) {
        Text(
            stringResource(title),
            Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
