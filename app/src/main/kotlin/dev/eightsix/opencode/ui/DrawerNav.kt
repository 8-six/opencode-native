package dev.eightsix.opencode.ui

import androidx.navigation3.runtime.NavKey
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

/** The destinations a drawer row can navigate to (03 §3). */
internal enum class DrawerDest {
    Sessions,
    ServerSettings,
    Mcp,
    Integrations,
    Terminal,
    Files,
    Servers,
    Settings,
}

/** One visible drawer row and the route it opens; [key] is null for the current route's self entry. */
internal data class DrawerLink(
    val dest: DrawerDest,
    val route: NavKey,
    val selected: Boolean,
)

internal fun serverIdOf(key: NavKey?): String? =
    when (key) {
        is HomeRoute -> key.serverId
        is SessionRoute -> key.serverId
        is ServerSettingsRoute -> key.serverId
        is McpRoute -> key.serverId
        is IntegrationsRoute -> key.serverId
        is FilesRoute -> key.serverId
        is TerminalRoute -> key.serverId
        else -> null
    }

/** Root screen below a drawer destination: the active server's Home, else the server list. */
internal fun rootFor(
    key: NavKey,
    activeServerId: String?,
): NavKey =
    when (key) {
        is ServerListRoute -> ServerListRoute
        is HomeRoute -> key
        is SettingsRoute -> activeServerId?.let { HomeRoute(it) } ?: ServerListRoute
        else -> serverIdOf(key)?.let { HomeRoute(it) } ?: ServerListRoute
    }

/** The stack a drawer destination leaves behind: a root plus the destination when it is not the root. */
internal fun goBackStack(
    key: NavKey,
    activeServerId: String?,
): List<NavKey> {
    val root = rootFor(key, activeServerId)
    return if (key == root) listOf(key) else listOf(root, key)
}

/** No drawer on onboarding or server add/edit, where leaving happens through their own actions. */
internal fun drawerEnabledFor(key: NavKey?): Boolean = key !is OnboardingRoute && key !is AddServerRoute && key !is EditServerRoute

/** Server whose navigation section is shown: the current server, or the active one on ServerList/Settings. */
internal fun drawerServerFor(
    currentKey: NavKey?,
    activeServerId: String?,
): String? =
    serverIdOf(currentKey)
        ?: activeServerId?.takeIf { currentKey is ServerListRoute || currentKey is SettingsRoute }

/** Drawer rows in display order for [currentKey], with the active selection and contextual Files/Terminal rows. */
internal fun drawerLinks(
    currentKey: NavKey?,
    drawerServer: String?,
    lastDirectory: String?,
): List<DrawerLink> {
    val links = mutableListOf<DrawerLink>()
    if (drawerServer != null) {
        val sid = drawerServer
        links +=
            DrawerLink(
                DrawerDest.Sessions,
                HomeRoute(sid),
                currentKey is HomeRoute || currentKey is SessionRoute,
            )
        links += DrawerLink(DrawerDest.ServerSettings, ServerSettingsRoute(sid), currentKey is ServerSettingsRoute)
        links += DrawerLink(DrawerDest.Mcp, McpRoute(sid), currentKey is McpRoute)
        links += DrawerLink(DrawerDest.Integrations, IntegrationsRoute(sid), currentKey is IntegrationsRoute)
        val sessionId = (currentKey as? SessionRoute)?.sessionId ?: (currentKey as? TerminalRoute)?.sessionId
        if (sessionId != null) {
            links += DrawerLink(DrawerDest.Terminal, TerminalRoute(sid, sessionId), currentKey is TerminalRoute)
        }
        val filesDirectory = (currentKey as? FilesRoute)?.directory ?: lastDirectory
        if (currentKey is FilesRoute || filesDirectory != null) {
            if (currentKey is FilesRoute) {
                links += DrawerLink(DrawerDest.Files, currentKey, true)
            } else if (filesDirectory != null) {
                links += DrawerLink(DrawerDest.Files, FilesRoute(sid, filesDirectory), false)
            }
        }
    }
    links += DrawerLink(DrawerDest.Servers, ServerListRoute, currentKey is ServerListRoute)
    links += DrawerLink(DrawerDest.Settings, SettingsRoute, currentKey is SettingsRoute)
    return links
}
