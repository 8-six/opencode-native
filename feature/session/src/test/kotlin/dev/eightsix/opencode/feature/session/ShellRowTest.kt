package dev.eightsix.opencode.feature.session

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.ShellMessage
import dev.eightsix.opencode.core.model.ShellOutput
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShellRowTest {
    @get:Rule
    val compose = createComposeRule()

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    @Test
    fun `running shell polls pages in cursor order`() {
        val message = ShellMessage(id = "m1", shellID = "sh1", command = "npm test", status = "running")
        val cursors = mutableListOf<Long>()
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(
                    LocalShellOutputFetcher provides { _, cursor ->
                        cursors += cursor
                        when (cursor) {
                            0L -> ShellOutput("first line\n", cursor = 1, size = 2)
                            else -> ShellOutput("second line", cursor = 2, size = 2)
                        }
                    },
                ) {
                    MessageItem(message)
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("second line", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("npm test", substring = true, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.session_tool_running), useUnmergedTree = true).assertIsDisplayed()
        assertTrue(cursors.take(2) == listOf(0L, 1L))
    }

    @Test
    fun `completed shell shows exit code and truncated notice`() {
        val message =
            ShellMessage(
                id = "m2",
                shellID = "sh2",
                command = "false",
                status = "completed",
                exit = JsonPrimitive(2),
                output = ShellOutput(output = "boom", cursor = 4, size = 4, truncated = true),
            )
        compose.setContent { OpenCodeTheme { MessageItem(message) } }
        compose.onNodeWithText("Exit 2", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.shell_output_truncated), useUnmergedTree = true).assertIsDisplayed()
    }
}
