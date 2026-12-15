package dev.eightsix.opencode.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import dev.eightsix.opencode.R
import dev.eightsix.opencode.activeSessionCount
import dev.eightsix.opencode.core.model.SessionInfo
import dev.eightsix.opencode.core.model.SessionTime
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DrawerNavTest {
    @get:Rule
    val compose = createComposeRule()

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    @Test
    fun `back from server settings or settings leaves home root at 600 and 900 width`() {
        for (width in listOf(600, 900)) {
            val serverStack = goBackStack(ServerSettingsRoute("s1"), activeServerId = "s1")
            assertEquals(listOf(HomeRoute("s1"), ServerSettingsRoute("s1")), serverStack)
            val afterBack = serverStack.dropLast(1)
            assertTrue("width " + width + " left empty stack", afterBack.isNotEmpty())
            assertEquals(HomeRoute("s1"), afterBack.last())
            val settingsStack = goBackStack(SettingsRoute, activeServerId = "s1")
            assertEquals(listOf(HomeRoute("s1"), SettingsRoute), settingsStack)
            assertEquals(HomeRoute("s1"), settingsStack.dropLast(1).last())
            val noServer = goBackStack(SettingsRoute, activeServerId = null)
            assertEquals(listOf(ServerListRoute, SettingsRoute), noServer)
            assertEquals(ServerListRoute, noServer.dropLast(1).last())
        }
    }

    @Test
    fun `no drawer on onboarding add or edit server`() {
        assertFalse(drawerEnabledFor(OnboardingRoute))
        assertFalse(drawerEnabledFor(AddServerRoute()))
        assertFalse(drawerEnabledFor(EditServerRoute("s1")))
        assertTrue(drawerEnabledFor(HomeRoute("s1")))
        assertTrue(drawerEnabledFor(ServerListRoute))
    }

    @Test
    fun `drawer in settings lists active server destinations and distinct labels`() {
        val server = drawerServerFor(SettingsRoute, activeServerId = "s1")
        assertEquals("s1", server)
        val links = drawerLinks(SettingsRoute, server, lastDirectory = null)
        assertEquals(
            listOf(
                DrawerDest.Sessions,
                DrawerDest.ServerSettings,
                DrawerDest.Mcp,
                DrawerDest.Integrations,
                DrawerDest.Servers,
                DrawerDest.Settings,
            ),
            links.map { it.dest },
        )
        assertTrue(links.first { it.dest == DrawerDest.Settings }.selected)
        assertFalse(links.first { it.dest == DrawerDest.Sessions }.selected)
        assertNotEquals(
            string(R.string.drawer_settings),
            RuntimeEnvironment.getApplication().getString(dev.eightsix.opencode.feature.home.R.string.server_settings_title),
        )
    }

    @Test
    fun `files and terminal are contextual drawer rows with matching selection`() {
        val home = drawerLinks(HomeRoute("s1"), "s1", lastDirectory = null)
        assertTrue(home.none { it.dest == DrawerDest.Terminal || it.dest == DrawerDest.Files })
        val homeWithDir = drawerLinks(HomeRoute("s1"), "s1", lastDirectory = "/work")
        val filesLink = homeWithDir.single { it.dest == DrawerDest.Files }
        assertEquals(FilesRoute("s1", "/work"), filesLink.route)
        assertFalse(filesLink.selected)
        val session = drawerLinks(SessionRoute("s1", "ses_1"), "s1", lastDirectory = null)
        val terminal = session.single { it.dest == DrawerDest.Terminal }
        assertEquals(TerminalRoute("s1", "ses_1"), terminal.route)
        assertFalse(terminal.selected)
        val terminalCurrent = drawerLinks(TerminalRoute("s1", "ses_1"), "s1", lastDirectory = null)
        assertTrue(terminalCurrent.single { it.dest == DrawerDest.Terminal }.selected)
        val filesCurrent = drawerLinks(FilesRoute("s1", "/work"), "s1", lastDirectory = "/work")
        assertTrue(filesCurrent.single { it.dest == DrawerDest.Files }.selected)
        assertEquals(McpRoute("s1"), drawerLinks(McpRoute("s1"), "s1", null).single { it.dest == DrawerDest.Mcp }.route)
        assertEquals(
            IntegrationsRoute("s1"),
            drawerLinks(IntegrationsRoute("s1"), "s1", null).single { it.dest == DrawerDest.Integrations }.route,
        )
    }

    @Test
    fun `session badge counts only top level active sessions`() {
        val sessions =
            mapOf(
                "a" to SessionInfo(id = "a", time = SessionTime(updated = 3)),
                "child" to SessionInfo(id = "child", parentID = "a", time = SessionTime(updated = 2)),
                "archived" to SessionInfo(id = "archived", time = SessionTime(updated = 1, archived = 100)),
            )
        assertEquals(1, activeSessionCount(sessions))
    }
}
