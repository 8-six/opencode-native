package dev.eightsix.opencode.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.eightsix.opencode.core.ui.AddServerRoute
import dev.eightsix.opencode.core.ui.HomeRoute
import dev.eightsix.opencode.core.ui.McpRoute
import dev.eightsix.opencode.core.ui.ServerListRoute
import dev.eightsix.opencode.core.ui.SessionRoute
import dev.eightsix.opencode.core.ui.SettingsRoute
import dev.eightsix.opencode.feature.connect.AddServerScreen
import dev.eightsix.opencode.feature.connect.ServerListScreen
import dev.eightsix.opencode.feature.home.HomeScreen
import dev.eightsix.opencode.feature.home.McpScreen
import dev.eightsix.opencode.feature.session.SessionScreen
import dev.eightsix.opencode.feature.settings.SettingsScreen

/** Root navigation graph (03). Each entry gets its own ViewModel store so per-server and per-session view models don't collide. */
@Composable
fun OpenCodeApp(
    versionName: String,
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(ServerListRoute)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider =
            entryProvider<NavKey> {
                entry<ServerListRoute> {
                    ServerListScreen(
                        onOpen = { backStack.add(HomeRoute(it.id)) },
                        onAdd = { backStack.add(AddServerRoute) },
                        onSettings = { backStack.add(SettingsRoute) },
                    )
                }
                entry<AddServerRoute> {
                    AddServerScreen(
                        onBack = { backStack.removeLastOrNull() },
                        onAdd = { profile ->
                            backStack.removeLastOrNull()
                            backStack.add(HomeRoute(profile.id))
                        },
                    )
                }
                entry<HomeRoute> { key ->
                    HomeScreen(
                        serverId = key.serverId,
                        onBack = { backStack.removeLastOrNull() },
                        onOpenSession = { backStack.add(SessionRoute(key.serverId, it)) },
                        onOpenMcp = { backStack.add(McpRoute(key.serverId)) },
                    )
                }
                entry<McpRoute> { key ->
                    McpScreen(
                        serverId = key.serverId,
                        onBack = { backStack.removeLastOrNull() },
                    )
                }
                entry<SessionRoute> { key ->
                    SessionScreen(
                        key.serverId,
                        key.sessionId,
                        onBack = { backStack.removeLastOrNull() },
                        onOpenSession = { backStack.add(SessionRoute(key.serverId, it)) },
                    )
                }
                entry<SettingsRoute> {
                    SettingsScreen(versionName, onBack = { backStack.removeLastOrNull() })
                }
            },
        modifier = modifier,
    )
}
