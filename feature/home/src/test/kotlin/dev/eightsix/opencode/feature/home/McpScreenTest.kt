package dev.eightsix.opencode.feature.home

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.McpServer
import dev.eightsix.opencode.core.model.McpStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class McpScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun string(
        id: Int,
        vararg args: Any,
    ) = RuntimeEnvironment.getApplication().getString(id, *args)

    private fun show(
        state: McpUiState,
        onConnect: (String) -> Unit = {},
        onRemove: (String) -> Unit = {},
    ) = compose.setContent {
        OpenCodeTheme {
            McpContent(state, {}, {}, onConnect, {}, { _, _, _ -> }, onRemove)
        }
    }

    @Test
    fun emptyListShowsMessage() {
        show(McpUiState(loading = false))
        compose.onNodeWithText(string(R.string.mcp_empty)).assertExists()
    }

    @Test
    fun switchConnectsADisconnectedServer() {
        var connected: String? = null
        show(
            McpUiState(servers = listOf(McpServer("docs", status = McpStatus("disabled"))), loading = false),
            onConnect = { connected = it },
        )
        compose.onNodeWithContentDescription(string(R.string.mcp_connection_switch, "docs")).performClick()
        assertEquals("docs", connected)
    }

    @Test
    fun removeButtonRemovesTheServer() {
        var removed: String? = null
        show(McpUiState(servers = listOf(McpServer("docs")), loading = false), onRemove = { removed = it })
        compose.onNodeWithContentDescription(string(R.string.mcp_remove)).performClick()
        assertEquals("docs", removed)
    }
}
