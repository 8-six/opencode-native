package dev.eightsix.opencode.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.eightsix.opencode.core.ui.AddServerRoute
import dev.eightsix.opencode.core.ui.EditServerRoute
import dev.eightsix.opencode.core.ui.HomeRoute
import dev.eightsix.opencode.core.ui.McpRoute
import dev.eightsix.opencode.core.ui.OnboardingRoute
import dev.eightsix.opencode.core.ui.ServerListRoute
import dev.eightsix.opencode.core.ui.ServerSettingsRoute
import dev.eightsix.opencode.core.ui.SessionRoute
import dev.eightsix.opencode.core.ui.SettingsRoute
import dev.eightsix.opencode.feature.connect.AddServerScreen
import dev.eightsix.opencode.feature.connect.EditServerScreen
import dev.eightsix.opencode.feature.connect.OnboardingScreen
import dev.eightsix.opencode.feature.connect.ServerListScreen
import dev.eightsix.opencode.feature.home.HomeScreen
import dev.eightsix.opencode.feature.home.McpScreen
import dev.eightsix.opencode.feature.home.ServerSettingsScreen
import dev.eightsix.opencode.feature.session.SessionScreen
import dev.eightsix.opencode.feature.settings.SettingsScreen

/** Root navigation graph (03). Each entry gets its own ViewModel store so per-server and per-session view models don't collide. */
@Composable
fun OpenCodeApp(
    versionName: String,
    showOnboarding: Boolean,
    onFinishOnboarding: () -> Unit,
    deepLink: DeepLink?,
    onConsumeDeepLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backStack = if (showOnboarding) rememberNavBackStack(OnboardingRoute) else rememberNavBackStack(ServerListRoute)
    val currentConsume by rememberUpdatedState(onConsumeDeepLink)
    LaunchedEffect(deepLink) {
        if (deepLink != null) {
            backStack.add(HomeRoute(deepLink.serverId))
            backStack.add(SessionRoute(deepLink.serverId, deepLink.sessionId))
            currentConsume()
        }
    }
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider =
            entryProvider<NavKey> {
                entry<OnboardingRoute> {
                    OnboardingScreen(
                        onStart = {
                            onFinishOnboarding()
                            backStack.removeLastOrNull()
                            backStack.add(ServerListRoute)
                            backStack.add(AddServerRoute)
                        },
                    )
                }
                entry<EditServerRoute> { key ->
                    EditServerScreen(key.serverId, onBack = { backStack.removeLastOrNull() })
                }
                entry<ServerListRoute> {
                    ServerListScreen(
                        onEdit = { backStack.add(EditServerRoute(it.id)) },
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
                        onOpenServerSettings = { backStack.add(ServerSettingsRoute(key.serverId)) },
                    )
                }
                entry<ServerSettingsRoute> { key ->
                    ServerSettingsScreen(key.serverId, onBack = { backStack.removeLastOrNull() })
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

/** A session to open straight away, from a notification tap. */
data class DeepLink(
    val serverId: String,
    val sessionId: String,
)
