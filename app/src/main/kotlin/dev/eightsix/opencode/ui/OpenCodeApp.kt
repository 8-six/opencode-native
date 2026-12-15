package dev.eightsix.opencode.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.eightsix.opencode.R
import dev.eightsix.opencode.core.ui.AddServerRoute
import dev.eightsix.opencode.core.ui.EditServerRoute
import dev.eightsix.opencode.core.ui.FilesRoute
import dev.eightsix.opencode.core.ui.HomeRoute
import dev.eightsix.opencode.core.ui.IntegrationsRoute
import dev.eightsix.opencode.core.ui.McpRoute
import dev.eightsix.opencode.core.ui.OnboardingRoute
import dev.eightsix.opencode.core.ui.ServerListRoute
import dev.eightsix.opencode.core.ui.ServerSettingsRoute
import dev.eightsix.opencode.core.ui.SessionRoute
import dev.eightsix.opencode.core.ui.SettingsRoute
import dev.eightsix.opencode.core.ui.TerminalRoute
import dev.eightsix.opencode.feature.connect.AddServerScreen
import dev.eightsix.opencode.feature.connect.EditServerScreen
import dev.eightsix.opencode.feature.connect.OnboardingScreen
import dev.eightsix.opencode.feature.connect.ServerListScreen
import dev.eightsix.opencode.feature.home.HomeScreen
import dev.eightsix.opencode.feature.home.IntegrationsScreen
import dev.eightsix.opencode.feature.home.McpScreen
import dev.eightsix.opencode.feature.home.ServerSettingsScreen
import dev.eightsix.opencode.feature.session.FilesScreen
import dev.eightsix.opencode.feature.session.SessionScreen
import dev.eightsix.opencode.feature.session.TerminalScreen
import dev.eightsix.opencode.feature.settings.SettingsScreen
import kotlinx.coroutines.launch

/** Root navigation graph (03). Each entry gets its own ViewModel store so per-server and per-session view models don't collide. */
@Composable
fun OpenCodeApp(
    versionName: String,
    showOnboarding: Boolean,
    onFinishOnboarding: () -> Unit,
    deepLink: DeepLink?,
    onConsumeDeepLink: () -> Unit,
    pairLink: String?,
    onConsumePairLink: () -> Unit,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    serverCount: Int = 0,
    sessionCount: Int = 0,
    activeServerId: String? = null,
) {
    // One call: switching between two remember slots when the onboarding flag flips would drop the Add server route.
    val backStack = rememberNavBackStack(if (showOnboarding) OnboardingRoute else ServerListRoute)
    val currentConsume by rememberUpdatedState(onConsumeDeepLink)
    LaunchedEffect(deepLink) {
        if (deepLink != null) {
            if (backStack.lastOrNull() !is HomeRoute) backStack.add(HomeRoute(deepLink.serverId))
            backStack.add(SessionRoute(deepLink.serverId, deepLink.sessionId))
            currentConsume()
        }
    }
    val currentConsumePair by rememberUpdatedState(onConsumePairLink)
    LaunchedEffect(pairLink) {
        if (pairLink != null) {
            backStack.add(AddServerRoute(pairLink))
            currentConsumePair()
        }
    }
    val drawer = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val currentKey = backStack.lastOrNull()
    val drawerServer = drawerServerFor(currentKey, activeServerId)
    val drawerEnabled = drawerEnabledFor(currentKey)
    var lastDirectory by rememberSaveable { mutableStateOf<String?>(null) }
    val keyDirectory = (currentKey as? FilesRoute)?.directory
    LaunchedEffect(keyDirectory) { keyDirectory?.takeIf { it.isNotBlank() }?.let { lastDirectory = it } }

    fun canGoBack(): Boolean = backStack.size > 1

    fun back() {
        if (canGoBack()) backStack.removeLastOrNull()
    }

    fun go(key: NavKey) {
        scope.launch { drawer.close() }
        val stack = goBackStack(key, activeServerId)
        backStack.clear()
        stack.forEach { backStack.add(it) }
    }

    val drawerBody: @Composable () -> Unit = {
        dev.eightsix.opencode.core.ui
            .OcDrawerHeader(stringResource(R.string.app_name), supporting = versionName)
        val links = drawerLinks(currentKey, drawerServer, lastDirectory)
        val serverDestinations =
            setOf(
                DrawerDest.Sessions,
                DrawerDest.ServerSettings,
                DrawerDest.Mcp,
                DrawerDest.Integrations,
                DrawerDest.Terminal,
                DrawerDest.Files,
            )
        val navLinks = links.filter { it.dest in serverDestinations }
        if (drawerServer != null && navLinks.isNotEmpty()) {
            dev.eightsix.opencode.core.ui.OcDrawerSection(stringResource(R.string.drawer_nav)) {
                navLinks.forEach { link ->
                    val (icon, label) = drawerIconAndLabel(link.dest)
                    dev.eightsix.opencode.core.ui.OcDrawerItem(
                        icon,
                        stringResource(label),
                        link.selected,
                        {
                            if ((link.dest == DrawerDest.Terminal || link.dest == DrawerDest.Files) && link.selected) {
                                scope.launch { drawer.close() }
                            } else {
                                go(link.route)
                            }
                        },
                        badge = if (link.dest == DrawerDest.Sessions) sessionCount.takeIf { it > 0 }?.toString() else null,
                    )
                }
            }
        }
        dev.eightsix.opencode.core.ui.OcDrawerSection(stringResource(R.string.drawer_general), divider = false) {
            links
                .filter { it.dest !in serverDestinations }
                .forEach { link ->
                    val (icon, label) = drawerIconAndLabel(link.dest)
                    dev.eightsix.opencode.core.ui.OcDrawerItem(
                        icon,
                        stringResource(label),
                        link.selected,
                        { go(link.route) },
                        badge = if (link.dest == DrawerDest.Servers) serverCount.takeIf { it > 0 }?.toString() else null,
                    )
                }
        }
    }
    val appContent: @Composable () -> Unit = {
        NavDisplay(
            backStack = backStack,
            onBack = { back() },
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            entryProvider =
                entryProvider<NavKey> {
                    entry<OnboardingRoute> {
                        OnboardingScreen(
                            onScan = {
                                onFinishOnboarding()
                                backStack.clear()
                                backStack.add(ServerListRoute)
                                backStack.add(AddServerRoute(scan = true))
                            },
                            onManual = {
                                onFinishOnboarding()
                                backStack.clear()
                                backStack.add(ServerListRoute)
                                backStack.add(AddServerRoute())
                            },
                        )
                    }
                    entry<EditServerRoute> { key ->
                        EditServerScreen(key.serverId, onBack = { back() })
                    }
                    entry<ServerListRoute> {
                        ServerListScreen(
                            onEdit = { backStack.add(EditServerRoute(it.id)) },
                            onOpen = { backStack.add(HomeRoute(it.id)) },
                            onAdd = { backStack.add(AddServerRoute()) },
                            onSettings = { backStack.add(SettingsRoute) },
                        )
                    }
                    entry<AddServerRoute> { key ->
                        AddServerScreen(
                            onBack = { back() },
                            initialLink = key.link,
                            startScanning = key.scan,
                            onAdd = { profile ->
                                back()
                                backStack.add(HomeRoute(profile.id))
                            },
                        )
                    }
                    entry<HomeRoute> { key ->
                        HomeEntry(
                            serverId = key.serverId,
                            canGoBack = canGoBack(),
                            onBack = { back() },
                            onOpenSession = { backStack.add(SessionRoute(key.serverId, it)) },
                            onOpenServerSettings = { backStack.add(ServerSettingsRoute(key.serverId)) },
                            onOpenTerminal = { backStack.add(TerminalRoute(key.serverId, it)) },
                            onOpenFiles = { backStack.add(FilesRoute(key.serverId, it)) },
                            onNewProject = { start -> backStack.add(FilesRoute(key.serverId, directory = start, picker = true)) },
                            onDirectory = { lastDirectory = it },
                        )
                    }
                    entry<ServerSettingsRoute> { key ->
                        ServerSettingsScreen(
                            key.serverId,
                            onBack = { back() },
                            onOpenMcp = { backStack.add(McpRoute(key.serverId)) },
                            onOpenIntegrations = { backStack.add(IntegrationsRoute(key.serverId)) },
                        )
                    }
                    entry<IntegrationsRoute> { key ->
                        IntegrationsScreen(key.serverId, onBack = { back() })
                    }
                    entry<McpRoute> { key ->
                        McpScreen(
                            serverId = key.serverId,
                            onBack = { back() },
                        )
                    }
                    entry<SessionRoute> { key ->
                        SessionScreen(
                            key.serverId,
                            key.sessionId,
                            onBack = { back() },
                            onOpenSession = { backStack.add(SessionRoute(key.serverId, it)) },
                            onOpenTerminal = { backStack.add(TerminalRoute(key.serverId, key.sessionId)) },
                            onOpenFiles = { backStack.add(FilesRoute(key.serverId, it)) },
                            onOpenFile = { dir, path -> backStack.add(FilesRoute(key.serverId, dir, path)) },
                            onOpenIntegrations = { backStack.add(IntegrationsRoute(key.serverId)) },
                            onDirectory = { lastDirectory = it },
                        )
                    }
                    entry<FilesRoute> { key ->
                        FilesScreen(
                            key.serverId,
                            key.directory,
                            onBack = { back() },
                            initialFile = key.file,
                            picker = key.picker,
                            onOpenSession = { id ->
                                back()
                                backStack.add(SessionRoute(key.serverId, id))
                            },
                        )
                    }
                    entry<TerminalRoute> { key ->
                        TerminalScreen(key.serverId, key.sessionId, onBack = { back() })
                    }
                    entry<SettingsRoute> {
                        SettingsScreen(versionName, onBack = { back() }, canGoBack = canGoBack())
                    }
                },
            transitionSpec = { pushTransition(reduceMotion) },
            popTransitionSpec = { popTransition(reduceMotion) },
            predictivePopTransitionSpec = { popTransition(reduceMotion) },
            modifier = modifier.background(MaterialTheme.colorScheme.background),
        )
    }
    if (!drawerEnabled) {
        appContent()
    } else {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth >= 840.dp) {
                // The permanent drawer is always visible, so root screens have no menu button to open it.
                androidx.compose.runtime.CompositionLocalProvider(
                    dev.eightsix.opencode.core.ui.LocalDrawerController provides null,
                ) {
                    androidx.compose.material3.PermanentNavigationDrawer(
                        drawerContent = { androidx.compose.material3.PermanentDrawerSheet { drawerBody() } },
                    ) { appContent() }
                }
            } else {
                androidx.compose.runtime.CompositionLocalProvider(
                    dev.eightsix.opencode.core.ui.LocalDrawerController provides { scope.launch { drawer.open() } },
                ) {
                    androidx.compose.material3.ModalNavigationDrawer(
                        drawerState = drawer,
                        drawerContent = { androidx.compose.material3.ModalDrawerSheet { drawerBody() } },
                    ) { appContent() }
                }
            }
        }
    }
}

private const val TRANSITION_MS = 250
private const val SLIDE_FRACTION = 0.3f

/** One short slide plus fade for every push; plain fade when motion is reduced. */
private fun pushTransition(reduceMotion: Boolean): ContentTransform {
    val spec = tween<Float>(TRANSITION_MS)
    if (reduceMotion) return fadeIn(spec) togetherWith fadeOut(spec)
    val slide = tween<IntOffset>(TRANSITION_MS)
    return (slideInHorizontally(slide) { (it * SLIDE_FRACTION).toInt() } + fadeIn(spec)) togetherWith
        (slideOutHorizontally(slide) { -(it * SLIDE_FRACTION).toInt() } + fadeOut(spec))
}

private fun popTransition(reduceMotion: Boolean): ContentTransform {
    val spec = tween<Float>(TRANSITION_MS)
    if (reduceMotion) return fadeIn(spec) togetherWith fadeOut(spec)
    val slide = tween<IntOffset>(TRANSITION_MS)
    return (slideInHorizontally(slide) { -(it * SLIDE_FRACTION).toInt() } + fadeIn(spec)) togetherWith
        (slideOutHorizontally(slide) { (it * SLIDE_FRACTION).toInt() } + fadeOut(spec))
}

/** A session to open straight away, from a notification tap. */
data class DeepLink(
    val serverId: String,
    val sessionId: String,
)

private val ExpandedWidth = 840.dp

/** Phones: the session list. Wide windows (tablets, unfolded foldables): list and open session side by side (03 §5). */
@Composable
private fun HomeEntry(
    serverId: String,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenServerSettings: () -> Unit,
    onOpenTerminal: (String) -> Unit,
    onOpenFiles: (String) -> Unit,
    onNewProject: (String) -> Unit,
    onDirectory: (String) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < ExpandedWidth) {
            HomeScreen(
                serverId,
                onBack,
                onOpenSession,
                onOpenServerSettings,
                onOpenFiles,
                onNewProject,
                onDirectory = onDirectory,
                canGoBack = canGoBack,
            )
        } else {
            Row(Modifier.fillMaxSize()) {
                HomeScreen(
                    serverId,
                    onBack,
                    { selected = it },
                    onOpenServerSettings,
                    onOpenFiles,
                    onNewProject,
                    Modifier.weight(LIST_WEIGHT),
                    onDirectory = onDirectory,
                    canGoBack = false,
                )
                VerticalDivider()
                val open = selected
                if (open == null) {
                    Box(Modifier.weight(DETAIL_WEIGHT).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.select_session))
                    }
                } else {
                    SessionScreen(
                        serverId,
                        open,
                        onBack = { selected = null },
                        onOpenSession = { selected = it },
                        onOpenTerminal = { onOpenTerminal(open) },
                        onOpenFiles = onOpenFiles,
                        onOpenFile = { dir, _ -> onOpenFiles(dir) },
                        modifier = Modifier.weight(DETAIL_WEIGHT),
                        onOpenIntegrations = onOpenServerSettings,
                        onDirectory = onDirectory,
                        key = open,
                    )
                }
            }
        }
    }
}

private const val LIST_WEIGHT = 0.38f
private const val DETAIL_WEIGHT = 0.62f

private fun drawerIconAndLabel(dest: DrawerDest): Pair<Int, Int> =
    when (dest) {
        DrawerDest.Sessions -> {
            dev.eightsix.opencode.core.designsystem.icons.OcIcons.Chat to R.string.drawer_sessions
        }

        DrawerDest.ServerSettings -> {
            dev.eightsix.opencode.core.designsystem.icons.OcIcons.Tune to R.string.drawer_server_settings
        }

        DrawerDest.Mcp -> {
            dev.eightsix.opencode.core.designsystem.icons.OcIcons.Hub to R.string.drawer_mcp
        }

        DrawerDest.Integrations -> {
            dev.eightsix.opencode.core.designsystem.icons.OcIcons.Extension to R.string.drawer_integrations
        }

        DrawerDest.Terminal -> {
            dev.eightsix.opencode.core.designsystem.icons.OcIcons.Terminal to R.string.drawer_terminal
        }

        DrawerDest.Files -> {
            dev.eightsix.opencode.core.designsystem.icons.OcIcons.FolderOpen to R.string.drawer_files
        }

        DrawerDest.Servers -> {
            dev.eightsix.opencode.core.designsystem.icons.OcIcons.Dns to R.string.drawer_servers
        }

        DrawerDest.Settings -> {
            dev.eightsix.opencode.core.designsystem.icons.OcIcons.Settings to R.string.drawer_settings
        }
    }
