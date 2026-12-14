package dev.eightsix.opencode.feature.session

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.McpServer
import dev.eightsix.opencode.core.model.McpStatus
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SessionInfoSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun parsesSessionPromptToolsAndSource() {
        val json =
            Json.parseToJsonElement(
                """{"data":{"prompt":{"source":"estimated","tools":[{"label":"read"},{"label":"shell"}]}}}""",
            )
        val usage = requireNotNull(parseContextUsage(json))
        assertEquals(listOf("read", "shell"), usage.tools)
        assertEquals("estimated", usage.toolsSource)
    }

    @Test
    fun sectionsStartCollapsedAndShowTheirOwnData() {
        var newProject = false
        val context =
            ContextState(
                usage = ContextUsage(20, 100, 0, emptyList(), listOf("read"), "estimated"),
                mcpServers = listOf(McpServer("test-server", status = McpStatus(type = "connected"))),
            )
        compose.setContent {
            OpenCodeTheme {
                SessionInfoSheet(
                    session = null,
                    messageCount = 0,
                    modelName = "Model",
                    effort = null,
                    context = context,
                    turns = emptyList(),
                    onRename = {},
                    onPick = {},
                    onNewProject = { newProject = true },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("read").assertDoesNotExist()
        compose.onNodeWithText("test-server").assertDoesNotExist()
        compose.onNodeWithText("New project").performClick()
        assertTrue(newProject)
        compose.onNodeWithText("Tools").performClick()
        compose.onNodeWithTag("session-info-list").performScrollToNode(hasText("read"))
        compose.onNodeWithText("read").assertIsDisplayed()
        compose.onNodeWithTag("session-info-list").performScrollToNode(hasText("MCP servers"))
        compose.onNodeWithText("MCP servers").performClick()
        compose.onNodeWithTag("session-info-list").performScrollToNode(hasText("test-server"))
        compose.onNodeWithText("test-server").assertIsDisplayed()
        compose.onNodeWithText("connected").assertExists()
    }
}
