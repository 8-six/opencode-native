package dev.eightsix.opencode.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.ui.OcIcon

/** What the server has configured: providers, integrations, plugins and saved permission rules. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerSettingsScreen(
    serverId: String,
    onBack: () -> Unit,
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
            LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                if (state.failed) {
                    item {
                        TextButton(onClick = viewModel::refresh) { Text(stringResource(R.string.server_settings_partial)) }
                    }
                }
                section(R.string.server_settings_providers)
                items(state.providers, key = { "p" + it.id }) { p ->
                    ListItem(headlineContent = { Text(p.name) }, supportingContent = { Text(p.activation) })
                }
                section(R.string.server_settings_integrations)
                items(state.integrations, key = { "i" + it.id }) { i ->
                    ListItem(
                        headlineContent = { Text(i.name) },
                        supportingContent = { Text(stringResource(R.string.server_settings_connections, i.connections.size)) },
                    )
                }
                section(R.string.server_settings_plugins)
                items(state.plugins, key = { "g" + it.id }) { p -> ListItem(headlineContent = { Text(p.id) }) }
                section(R.string.server_settings_saved)
                items(state.saved, key = { "s" + it.id }) { s ->
                    ListItem(
                        headlineContent = { Text(s.action) },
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

private fun androidx.compose.foundation.lazy.LazyListScope.section(title: Int) {
    item(key = "h" + title) {
        Text(
            stringResource(title),
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
