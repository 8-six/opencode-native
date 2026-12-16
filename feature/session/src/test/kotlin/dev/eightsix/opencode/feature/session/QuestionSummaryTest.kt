package dev.eightsix.opencode.feature.session

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuestionSummaryTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun rendersOneCardPerQuestionAndMultiAnswersAsChips() {
        compose.setContent {
            OpenCodeTheme {
                QuestionSummary(
                    listOf(
                        "First question?" to listOf("Alpha (Recommended)"),
                        "Second question?" to listOf("Beta (Recommended)", "Gamma"),
                    ),
                )
            }
        }
        compose.onAllNodesWithTag("question-summary-card").assertCountEquals(2)
        compose.onNodeWithText("First question?").assertIsDisplayed()
        compose.onNodeWithText("Second question?").assertIsDisplayed()
        compose.onNodeWithText("Alpha").assertIsDisplayed()
        compose.onNodeWithText("Beta").assertIsDisplayed()
        compose.onNodeWithText("Gamma").assertIsDisplayed()
        compose.onAllNodesWithTag("question-answer-chip", useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithText("Alpha (Recommended)").assertDoesNotExist()
        compose.onNode(hasText("Recommended", substring = true)).assertDoesNotExist()
    }
}
