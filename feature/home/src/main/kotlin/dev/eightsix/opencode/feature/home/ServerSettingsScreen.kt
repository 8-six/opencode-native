package dev.eightsix.opencode.feature.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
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
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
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
    onOpenMemory: () -> Unit = {},
    viewModel: ServerSettingsViewModel =
        hiltViewModel<ServerSettingsViewModel, ServerSettingsViewModel.Factory>(creationCallback = { it.create(serverId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overview by viewModel.overview.collectAsStateWithLifecycle()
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
            LazyColumn(contentPadding = PaddingValues(start = OcDimens.sizes.rowPadH, end = OcDimens.sizes.rowPadH, bottom = 32.dp)) {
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
                overviewItems(overview, viewModel::setShell, viewModel::setExperimental)
                item(key = "mcp") {
                    Surface(
                        Modifier.padding(top = OcDimens.sizes.sectionTop),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = groupedShape(0, 2),
                    ) {
                        OcSettingRow(
                            OcIcons.Hub,
                            stringResource(R.string.mcp_title),
                            null,
                            Modifier.clickable(role = Role.Button, onClick = onOpenMcp),
                        )
                    }
                }
                item(key = "integrations") {
                    val connected = state.integrations.count { it.connections.isNotEmpty() }
                    Surface(
                        Modifier.padding(top = OcDimens.seam),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = groupedShape(1, 2),
                    ) {
                        OcSettingRow(
                            OcIcons.Key,
                            stringResource(R.string.server_settings_integrations),
                            pluralStringResource(R.plurals.server_settings_connected, connected, connected, state.integrations.size),
                            Modifier.clickable(role = Role.Button, onClick = onOpenIntegrations),
                        )
                    }
                }
                if (state.plugins.any { isMemoryPlugin(it.id) }) {
                    item(key = "extras-title") {
                        OcGroupTitle(R.string.server_settings_extras, Modifier.padding(top = OcDimens.sizes.sectionTop))
                    }
                    item(key = "memory") {
                        Surface(
                            Modifier.padding(top = OcDimens.seam),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = groupedShape(0, 1),
                        ) {
                            OcSettingRow(
                                OcIcons.Memory,
                                stringResource(R.string.server_settings_memory),
                                stringResource(R.string.server_settings_memory_summary),
                                Modifier.clickable(role = Role.Button, onClick = onOpenMemory),
                            )
                        }
                    }
                }
                pluginSection(state.plugins)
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

/** True when the optional opencode-mem plugin is installed on the server. */
internal fun isMemoryPlugin(id: String): Boolean = id.contains("opencode-mem", ignoreCase = true)

private fun androidx.compose.foundation.lazy.LazyListScope.pluginSection(plugins: List<dev.eightsix.opencode.core.model.PluginInfo>) {
    if (plugins.isEmpty()) return
    val (official, other) = plugins.partition { it.id.startsWith("opencode.") }
    item(key = "plugins-title") {
        dev.eightsix.opencode.core.ui
            .OcGroupTitle(R.string.server_settings_plugins, Modifier.padding(top = OcDimens.sizes.sectionTop))
    }
    if (official.isNotEmpty()) {
        item(key = "plugins-official") { OfficialPlugins(official, isOnly = other.isEmpty()) }
    }
    items(other.size, key = { "g" + other[it].id }) { i ->
        Surface(
            Modifier.padding(top = OcDimens.seam),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = groupedShape(i, other.size),
        ) { OcSettingRow(OcIcons.Extension, other[i].id, null) }
    }
}

@Composable
private fun OfficialPlugins(
    plugins: List<dev.eightsix.opencode.core.model.PluginInfo>,
    isOnly: Boolean,
) {
    var open by androidx.compose.runtime.saveable
        .rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Surface(
        Modifier.padding(bottom = if (isOnly) 0.dp else OcDimens.seam).animateSize(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = if (isOnly) groupedShape(0, 1) else groupedShape(0, 2),
    ) {
        Column {
            OcSettingRow(
                OcIcons.Extension,
                stringResource(R.string.server_settings_plugins_official),
                pluralStringResource(R.plurals.server_settings_plugin_count, plugins.size, plugins.size),
                Modifier.clickable(role = Role.Button) { open = !open },
            )
            if (open) {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(vertical = 4.dp)) {
                    plugins.forEach {
                        Text(
                            it.id.removePrefix("opencode."),
                            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.animateSize(): Modifier = this.animateContentSize()
