package dev.eightsix.opencode.feature.session

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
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
    fun contextSegmentsRespectMinimumWidthAndGaps() {
        val buckets =
            listOf(
                ContextBucket("shell", 90_000, 10),
                ContextBucket("chat", 500, 1),
                ContextBucket("files", 9_500, 5),
            )
        val widths = contextSegmentWidths(buckets, 300.dp, 3.dp, 8.dp)
        assertEquals(3, widths.size)
        assertTrue("tiny segment ${widths[1]} must keep the 8dp floor", widths[1].value >= 8f - 0.01f)
        assertTrue(widths[2].value >= 8f)
        assertEquals(300f - 6f, widths.sumOf { it.value.toDouble() }.toFloat(), 0.2f)
        assertEquals(300.dp, contextSegmentWidths(buckets.take(1), 300.dp, 3.dp, 8.dp).single())
        // Equal buckets split available space evenly.
        val even = contextSegmentWidths(listOf(ContextBucket("a", 1, 0), ContextBucket("b", 1, 0)), 100.dp, 2.dp, 8.dp)
        assertEquals(listOf(49f, 49f), even.map { it.value })
    }

    @Test
    fun sectionsStartCollapsedAndShowTheirOwnData() {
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
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("20 / 100", substring = true).assertIsDisplayed()
        compose.onNodeWithText("read").assertDoesNotExist()
        compose.onNodeWithText("test-server").assertDoesNotExist()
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
