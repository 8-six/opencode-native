package dev.eightsix.opencode.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.IntegrationInfo
import dev.eightsix.opencode.core.model.IntegrationMethod
import dev.eightsix.opencode.core.ui.OcGroupTitle
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcSettingRow
import dev.eightsix.opencode.core.ui.groupSection
import dev.eightsix.opencode.core.ui.groupedShape
import dev.eightsix.opencode.core.ui.userMessage

/** What the server has configured: providers, integrations, plugins and saved permission rules. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
            var query by rememberSaveable { mutableStateOf("") }
            val integrations =
                remember(state.integrations, query) {
                    state.integrations
                        .filter { it.name.contains(query.trim(), ignoreCase = true) }
                        .sortedByDescending { it.connections.isNotEmpty() }
                }
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
                if (state.failed) {
                    item(key = "failed") {
                        TextButton(onClick = viewModel::refresh) { Text(stringResource(R.string.server_settings_partial)) }
                    }
                }
                if (state.loading) {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                    }
                }
                item(key = "mcp") {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = groupedShape(0, 1)) {
                        OcSettingRow(
                            OcIcons.Hub,
                            stringResource(R.string.mcp_title),
                            null,
                            Modifier.clickable(role = Role.Button, onClick = onOpenMcp),
                        ) { OcIcon(OcIcons.ChevronRight, null) }
                    }
                }
                groupSection(R.string.server_settings_providers, state.providers, { "p" + it.id }) { p ->
                    OcSettingRow(
                        OcIcons.SmartToy,
                        p.name,
                        p.activation.replaceFirstChar { it.uppercase() },
                    )
                }
                if (state.integrations.isNotEmpty()) {
                    item(key = "integrations-title") { OcGroupTitle(R.string.server_settings_integrations, Modifier.padding(top = 24.dp)) }
                    item(key = "integrations-search") {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            placeholder = { Text(stringResource(R.string.server_settings_search)) },
                            leadingIcon = { OcIcon(OcIcons.Search, null) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large,
                        )
                    }
                    if (integrations.isEmpty()) {
                        item(key = "integrations-none") {
                            Text(
                                stringResource(R.string.server_settings_no_match),
                                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(integrations.size, key = { "i" + integrations[it].id }) { n ->
                        val i = integrations[n]
                        Surface(
                            Modifier.padding(top = if (n == 0) 0.dp else 2.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = groupedShape(n, integrations.size),
                        ) {
                            OcSettingRow(
                                if (i.connections.isEmpty()) OcIcons.LockOpen else OcIcons.Key,
                                i.name,
                                pluralStringResource(R.plurals.server_settings_connections, i.connections.size, i.connections.size),
                            ) {
                                if (i.methods.any { it.type != "env" }) {
                                    TextButton(onClick = { connecting = i }) { Text(stringResource(R.string.integration_connect)) }
                                }
                            }
                        }
                    }
                }
                groupSection(R.string.server_settings_plugins, state.plugins, { "g" + it.id }) { p ->
                    OcSettingRow(OcIcons.Extension, p.id, null)
                }
                groupSection(R.string.server_settings_saved, state.saved, { "s" + it.id }) { s ->
                    OcSettingRow(OcIcons.Shield, s.action, s.resource) {
                        IconButton(onClick = { viewModel.removeSaved(s.id) }) {
                            OcIcon(OcIcons.Delete, stringResource(R.string.server_settings_remove))
                        }
                    }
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
