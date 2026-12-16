package dev.eightsix.opencode.feature.connect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcIconBadge
import dev.eightsix.opencode.core.ui.OcMenu
import dev.eightsix.opencode.core.ui.OcMenuGroup
import dev.eightsix.opencode.core.ui.OcMenuItem
import dev.eightsix.opencode.core.ui.OcRow
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.OcTopBarVariant
import dev.eightsix.opencode.core.ui.groupedShape
import kotlinx.coroutines.launch

/** Online green with at least 4.5:1 contrast on the current surface (a deep green on light themes, a light one on dark). */
@Composable
private fun healthGreen() =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        androidx.compose.ui.graphics
            .Color(0xFF6DD58C)
    } else {
        androidx.compose.ui.graphics
            .Color(0xFF1B6E3A)
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerListScreen(
    onOpen: (ServerProfile) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onEdit: (ServerProfile) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConnectViewModel = hiltViewModel(),
) {
    val state by viewModel.servers.collectAsState()
    val health by viewModel.health.collectAsState()
    LaunchedEffect(Unit) { viewModel.pingAll() }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var removing by remember { mutableStateOf<ServerProfile?>(null) }
    val snackbars = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.servers_removed)
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            OcTopBar(
                title = { Text(stringResource(R.string.servers_title)) },
                variant = OcTopBarVariant.LargeFlexible,
                navigationIcon = {
                    val drawer = dev.eightsix.opencode.core.ui.LocalDrawerController.current
                    if (drawer != null) {
                        IconButton(onClick = drawer) {
                            OcIcon(OcIcons.Menu, stringResource(dev.eightsix.opencode.core.ui.R.string.action_open_navigation))
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSettings) {
                        OcIcon(OcIcons.Settings, stringResource(R.string.servers_settings))
                    }
                },
                scrollBehavior = scroll,
            )
        },
        snackbarHost = {
            dev.eightsix.opencode.core.ui
                .OcSnackbarHost(snackbars)
        },
        floatingActionButton = {
            dev.eightsix.opencode.core.ui.OcExtendedFab(
                text = stringResource(R.string.servers_add),
                onClick = onAdd,
            )
        },
    ) { padding ->
        val profiles = state?.profiles.orEmpty()
        removing?.let { target ->
            dev.eightsix.opencode.core.ui.OcConfirmDialog(
                stringResource(R.string.servers_remove_title, target.name),
                stringResource(R.string.servers_remove_body),
                stringResource(R.string.servers_remove),
                onConfirm = {
                    viewModel.remove(target.id)
                    removing = null
                    scope.launch { snackbars.showSnackbar(removedMessage) }
                },
                onDismiss = { removing = null },
                destructive = true,
            )
        }
        if (state != null && profiles.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    modifier = Modifier.size(144.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.Dns, null, Modifier.size(56.dp)) }
                }
                Text(stringResource(R.string.servers_empty_title), style = MaterialTheme.typography.headlineSmallEmphasized)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding() + 96.dp,
                    ),
            ) {
                itemsIndexed(profiles, key = { _, it -> it.id }) { index, profile ->
                    Surface(
                        Modifier
                            .padding(horizontal = OcDimens.sizes.rowPadH)
                            .padding(top = if (index == 0) 0.dp else OcDimens.seam),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = groupedShape(index, profiles.size),
                    ) {
                        OcRow(
                            profile.name,
                            Modifier.clickable(role = Role.Button) { onOpen(profile) },
                            leading = { OcIconBadge(OcIcons.Dns) },
                            titleMaxLines = 1,
                            below = {
                                val host = profile.baseUrls.first().substringAfter("://")
                                val h = health[profile.id]
                                Column {
                                    if (host != profile.name) {
                                        Text(host, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                    }
                                    val (label, color) =
                                        when {
                                            h?.up == true -> {
                                                val v = h.version?.let { " · v$it" }.orEmpty()
                                                stringResource(R.string.servers_online, h.ms) + v to healthGreen()
                                            }

                                            h?.up == false && h.auth -> {
                                                stringResource(R.string.servers_auth) to MaterialTheme.colorScheme.error
                                            }

                                            h?.up == false -> {
                                                stringResource(R.string.servers_offline) to MaterialTheme.colorScheme.error
                                            }

                                            else -> {
                                                stringResource(R.string.servers_checking) to MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(Modifier.size(8.dp).background(color, CircleShape))
                                        Text(
                                            label,
                                            color = color,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            },
                            trailing = {
                                var menu by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(onClick = { menu = true }) {
                                        OcIcon(OcIcons.MoreVert, stringResource(R.string.servers_more))
                                    }
                                    OcMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                        OcMenuGroup {
                                            OcMenuItem(
                                                stringResource(R.string.servers_edit),
                                                onClick = {
                                                    menu = false
                                                    onEdit(profile)
                                                },
                                                icon = OcIcons.Edit,
                                            )
                                        }
                                        OcMenuGroup {
                                            OcMenuItem(
                                                stringResource(R.string.servers_remove),
                                                onClick = {
                                                    menu = false
                                                    removing = profile
                                                },
                                                icon = OcIcons.Delete,
                                                destructive = true,
                                            )
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
