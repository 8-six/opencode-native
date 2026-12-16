package dev.eightsix.opencode.feature.session

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.ReasoningPart
import dev.eightsix.opencode.core.model.ReasoningTime
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TranscriptDensityTest {
    @get:Rule
    val compose = createComposeRule()

    private fun wait(id: String) = ToolPart(id = id, name = "wait", state = ToolState.Completed())

    private fun thought(text: String) = ReasoningPart(text = text, time = ReasoningTime(created = 1_000, completed = 3_500))

    @Test
    fun `repeated wait and thought rows share one scannable activity container`() {
        val message =
            AssistantMessage(
                id = "a-activity",
                content =
                    listOf(
                        thought("first thought"),
                        wait("w1"),
                        thought("second thought"),
                        wait("w2"),
                        wait("w3"),
                    ),
            )
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalToolDisplay provides ToolDisplay()) {
                    MessageItem(message)
                }
            }
        }
        compose.onNodeWithText("Wait ×3").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("activity-run").assertExists()
        compose.onAllNodesWithText("Thought for", substring = true, useUnmergedTree = true).assertCountEquals(2)
        compose.onAllNodesWithText("Wait", useUnmergedTree = true).assertCountEquals(3)
        compose.onNodeWithText("first thought", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("second thought", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `single thought stays a standalone reasoning row without an activity card`() {
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalToolDisplay provides ToolDisplay()) {
                    MessageItem(AssistantMessage(id = "a-thought", content = listOf(thought("only thought"))))
                }
            }
        }
        compose.onNodeWithText("Thought for", substring = true).assertExists()
        compose.onAllNodesWithTag("activity-run").assertCountEquals(0)
    }
}
