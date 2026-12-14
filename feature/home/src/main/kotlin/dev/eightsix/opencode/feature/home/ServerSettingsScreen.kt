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
    onOpenIntegrations: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerSettingsViewModel =
        hiltViewModel<ServerSettingsViewModel, ServerSettingsViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
                item(key = "integrations") {
                    val connected = state.integrations.count { it.connections.isNotEmpty() }
                    Surface(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceContainer, shape = groupedShape(0, 1)) {
                        OcSettingRow(
                            OcIcons.Key,
                            stringResource(R.string.server_settings_integrations),
                            pluralStringResource(R.plurals.server_settings_connected, connected, connected, state.integrations.size),
                            Modifier.clickable(role = Role.Button, onClick = onOpenIntegrations),
                        ) { OcIcon(OcIcons.ChevronRight, null) }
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
