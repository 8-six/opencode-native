package dev.eightsix.opencode.feature.home

import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.McpServer
import dev.eightsix.opencode.core.model.McpStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import androidx.core.graphics.Insets as CoreInsets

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

    @Test
    fun `last server row stays above the navigation bar inset`() {
        val servers = (0 until 30).map { McpServer("server-$it", status = McpStatus("disabled")) }
        var rootView: android.view.View? = null
        compose.setContent {
            OpenCodeTheme {
                rootView = LocalView.current
                McpContent(McpUiState(servers = servers, loading = false), {}, {}, {}, {}, { _, _, _ -> }, {})
            }
        }
        compose.waitForIdle()
        val density = compose.density.density
        val navPx = (40 * density).toInt()
        compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(
                rootView!!,
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), CoreInsets.of(0, 0, 0, navPx))
                    .build(),
            )
        }
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("server-29"))
        compose.waitForIdle()
        val rootBottom =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .boundsInRoot.bottom
        val lastBottom =
            compose
                .onNodeWithText("server-29")
                .fetchSemanticsNode()
                .boundsInRoot.bottom
        assertTrue(
            "last row bottom $lastBottom must be above ${rootBottom - navPx}",
            lastBottom <= rootBottom - navPx + 1f,
        )
    }
}
