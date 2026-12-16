package dev.eightsix.opencode.feature.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.model.IntegrationInfo
import dev.eightsix.opencode.core.model.IntegrationMethod
import dev.eightsix.opencode.core.ui.LocalDrawerController
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcConfirmDialog
import dev.eightsix.opencode.core.ui.OcDrawerMenu
import dev.eightsix.opencode.core.ui.OcGroupTitle
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcMenu
import dev.eightsix.opencode.core.ui.OcMenuGroup
import dev.eightsix.opencode.core.ui.OcMenuItem
import dev.eightsix.opencode.core.ui.OcRow
import dev.eightsix.opencode.core.ui.OcSettingRow
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.groupSection
import dev.eightsix.opencode.core.ui.groupedShape
import dev.eightsix.opencode.core.ui.userMessage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Every integration the server offers; a row with connections opens into the list of them. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IntegrationsScreen(
    serverId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerSettingsViewModel =
        hiltViewModel<ServerSettingsViewModel, ServerSettingsViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var connecting by remember { mutableStateOf<IntegrationInfo?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(setOf<String>()) }
    val items =
        remember(state.integrations, query) {
            state.integrations
                .filter { it.name.contains(query.trim(), ignoreCase = true) }
                .sortedByDescending { it.connections.isNotEmpty() }
        }
    Scaffold(
        modifier = modifier,
        topBar = {
            OcTopBar(
                title = { Text(stringResource(R.string.server_settings_integrations)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
                actions = {
                    LocalDrawerController.current?.let { OcDrawerMenu(it) }
                    dev.eightsix.opencode.core.ui.RefreshButton(
                        onClick = viewModel::refresh,
                        description = stringResource(R.string.mcp_refresh),
                        loading = state.loading,
                    )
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
            LazyColumn(contentPadding = PaddingValues(start = OcDimens.sizes.rowPadH, end = OcDimens.sizes.rowPadH, bottom = 32.dp)) {
                if (state.loading) {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                    }
                }
                item(key = "search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        placeholder = { Text(stringResource(R.string.server_settings_search)) },
                        leadingIcon = { OcIcon(OcIcons.Search, null) },
                        singleLine = true,
                        shape = CircleShape,
                    )
                }
                if (items.isEmpty() && !state.loading) {
                    item(key = "none") {
                        Text(
                            stringResource(R.string.server_settings_no_match),
                            Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(items.size, key = { items[it].id }) { n ->
                    val i = items[n]
                    val expanded = i.id in open
                    val canExpand = i.connections.isNotEmpty()
                    Surface(
                        Modifier.padding(top = if (n == 0) 0.dp else 2.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = groupedShape(n, items.size),
                    ) {
                        Column(if (LocalReduceMotion.current) Modifier else Modifier.animateContentSize()) {
                            val state = stringResource(if (expanded) R.string.section_expanded else R.string.section_collapsed)
                            OcSettingRow(
                                if (canExpand) OcIcons.Key else OcIcons.LockOpen,
                                i.name,
                                pluralStringResource(R.plurals.server_settings_connections, i.connections.size, i.connections.size),
                                Modifier
                                    .semantics { if (canExpand) stateDescription = state }
                                    .clickable(role = Role.Button) {
                                        if (canExpand) open = if (expanded) open - i.id else open + i.id else connecting = i
                                    },
                            ) {
                                if (canExpand) {
                                    OcIcon(if (expanded) OcIcons.ExpandLess else OcIcons.ExpandMore, null)
                                } else if (i.methods.any { it.type != "env" }) {
                                    dev.eightsix.opencode.core.ui
                                        .OcButton(onClick = { connecting = i }) { Text(stringResource(R.string.integration_connect)) }
                                }
                            }
                            dev.eightsix.opencode.core.ui.OcCollapsible(expanded) {
                                Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                                    i.connections.forEach { conn ->
                                        ConnectionRow(
                                            conn,
                                            onRename = { id, label -> viewModel.renameCredential(id, label) },
                                            onActivate = viewModel::activateCredential,
                                            onRemove = viewModel::removeCredential,
                                        )
                                    }
                                    if (i.methods.any { it.type != "env" }) {
                                        OcButton(onClick = { connecting = i }, Modifier.padding(start = 8.dp, bottom = 4.dp)) {
                                            OcIcon(OcIcons.Add, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.integration_add_another))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One stored connection. Credentials can be renamed, made active or removed; environment variables are read-only. */
@Composable
private fun ConnectionRow(
    conn: kotlinx.serialization.json.JsonElement,
    onRename: (String, String) -> Unit,
    onActivate: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val o = conn as? JsonObject
    val id = (o?.get("id") as? kotlinx.serialization.json.JsonPrimitive)?.content
    val isCredential = (o?.get("type") as? kotlinx.serialization.json.JsonPrimitive)?.content == "credential" && id != null
    val method = (o?.get("method") as? kotlinx.serialization.json.JsonPrimitive)?.content
    val status = (o?.get("status") as? kotlinx.serialization.json.JsonPrimitive)?.content
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    val label = connectionLabel(conn)
    OcRow(
        label,
        supporting = listOfNotNull(method, status).joinToString(" · ").takeIf { it.isNotEmpty() },
        titleMaxLines = 1,
        leading = { OcIcon(if (status == "active" || status == null) OcIcons.Check else OcIcons.Key, null) },
        trailing = {
            if (isCredential) {
                Box {
                    IconButton(onClick = { menu = true }) { OcIcon(OcIcons.MoreVert, stringResource(R.string.integration_manage)) }
                    OcMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        OcMenuGroup {
                            OcMenuItem(
                                stringResource(R.string.integration_rename),
                                onClick = {
                                    menu = false
                                    renaming = true
                                },
                                icon = OcIcons.Edit,
                            )
                            if (status != "active") {
                                OcMenuItem(
                                    stringResource(R.string.integration_use),
                                    onClick = {
                                        menu = false
                                        onActivate(id!!)
                                    },
                                    icon = OcIcons.Check,
                                )
                            }
                        }
                        OcMenuGroup {
                            OcMenuItem(
                                stringResource(R.string.integration_remove),
                                onClick = {
                                    menu = false
                                    removing = true
                                },
                                icon = OcIcons.Delete,
                                destructive = true,
                            )
                        }
                    }
                }
            }
        },
    )
    if (renaming) {
        var text by remember { mutableStateOf(label) }
        OcConfirmDialog(
            title = stringResource(R.string.integration_rename),
            body = "",
            confirmLabel = stringResource(R.string.integration_save),
            onConfirm = {
                renaming = false
                onRename(id!!, text.trim())
            },
            onDismiss = { renaming = false },
            confirmEnabled = text.isNotBlank(),
            dismissLabel = stringResource(R.string.integration_dismiss),
        ) {
            OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }
    if (removing) {
        OcConfirmDialog(
            title = stringResource(R.string.integration_remove),
            body = stringResource(R.string.integration_remove_confirm, label),
            confirmLabel = stringResource(R.string.integration_remove),
            onConfirm = {
                removing = false
                onRemove(id!!)
            },
            onDismiss = { removing = false },
            destructive = true,
            dismissLabel = stringResource(R.string.integration_dismiss),
        )
    }
}

/** A connection is an opaque server object; show its name-like field, else its id. */
private fun connectionLabel(conn: kotlinx.serialization.json.JsonElement): String {
    val o = conn as? JsonObject ?: return conn.toString()
    for (k in listOf("label", "name", "email", "account", "id")) {
        (o[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.let { return it }
    }
    return o.entries
        .firstOrNull()
        ?.value
        ?.toString() ?: "—"
}

internal class ConnectActions(
    val onClose: () -> Unit,
    val onDismissError: () -> Unit,
    val onCancel: () -> Unit,
    val onComplete: (String?) -> Unit,
    val onKey: (String, String) -> Unit,
    val onMethod: (String, IntegrationMethod) -> Unit,
)

@Composable
internal fun ConnectDialogs(
    connecting: IntegrationInfo?,
    state: ServerSettingsState,
    actions: ConnectActions,
) {
    val onClose = actions.onClose
    val uriHandler = LocalUriHandler.current
    state.connectError?.let {
        OcConfirmDialog(
            title = null,
            body = it.userMessage(),
            confirmLabel = null,
            onConfirm = {},
            onDismiss = actions.onDismissError,
            dismissLabel = stringResource(R.string.integration_dismiss),
        )
    }
    val attempt = state.attempt
    if (attempt != null) {
        var code by remember(attempt.attemptId) { mutableStateOf("") }
        OcConfirmDialog(
            title = stringResource(R.string.integration_signing_in),
            body = "",
            confirmLabel = if (attempt.needsCode) stringResource(R.string.integration_submit) else null,
            onConfirm = { actions.onComplete(code.trim()) },
            onDismiss = actions.onCancel,
            confirmEnabled = code.isNotBlank(),
            dismissLabel = stringResource(R.string.integration_dismiss),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                attempt.instructions?.let { Text(it) }
                attempt.url?.let { url ->
                    OcButton(onClick = { uriHandler.openUri(url) }) { Text(stringResource(R.string.integration_open)) }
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
        }
    } else if (connecting != null) {
        var key by remember(connecting.id) { mutableStateOf("") }
        OcConfirmDialog(
            title = connecting.name,
            body = "",
            confirmLabel = if (connecting.methods.any { it.type == "key" }) stringResource(R.string.integration_save_key) else null,
            onConfirm = {
                actions.onKey(connecting.id, key.trim())
                onClose()
            },
            onDismiss = onClose,
            confirmEnabled = key.isNotBlank(),
            dismissLabel = stringResource(R.string.integration_dismiss),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (connecting.methods.any { it.type == "key" }) {
                    OutlinedTextField(
                        key,
                        { key = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.integration_key)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                    )
                    connecting.methods.firstOrNull { it.type == "env" }?.names?.firstOrNull()?.let {
                        Text(
                            stringResource(R.string.integration_env_hint, it),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                connecting.methods.filter { it.type != "key" && it.type != "env" && it.id != null }.forEach { method ->
                    dev.eightsix.opencode.core.ui.OcButton(
                        onClick = {
                            actions.onMethod(connecting.id, method)
                            onClose()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(method.label ?: method.type) }
                }
            }
        }
    }
}
