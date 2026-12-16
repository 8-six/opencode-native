package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.MessageTime
import dev.eightsix.opencode.core.model.ModelRef
import dev.eightsix.opencode.core.model.ReasoningPart
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.UserMessage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MessageActionsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun assistantTextKeepsOnlyTextParts() {
        val message =
            AssistantMessage(
                id = "a",
                content = listOf(TextPart(text = " one "), ReasoningPart(text = "thinking"), TextPart(text = "two")),
            )
        assertEquals("one\n\ntwo", assistantText(message))
    }

    @Test
    fun revertDimsTheBoundaryAndEverythingAfter() {
        val messages = listOf(UserMessage(id = "u1"), AssistantMessage(id = "a1"), UserMessage(id = "u2"), AssistantMessage(id = "a2"))
        assertEquals(setOf("u2", "a2"), revertedIds(messages, "u2"))
        assertEquals(emptySet<String>(), revertedIds(messages, null))
        assertEquals(emptySet<String>(), revertedIds(messages, "gone"))
    }

    @Test
    fun longPressOnAPromptOffersItsActions() {
        var edited: String? = null
        var forkBefore: String? = "unset"
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(
                    LocalMessageActions provides MessageActions(onEdit = { edited = it.id }, onFork = { forkBefore = it }),
                ) {
                    MessageItem(UserMessage(id = "u1", text = "fix the build"))
                }
            }
        }
        compose.onNodeWithText("fix the build").performTouchInput { longClick() }
        listOf("Copy", "Select text", "Fork from here", "Revert to here").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Edit and resend").performClick()
        assertEquals("u1", edited)
        compose.onNodeWithText("fix the build").performTouchInput { longClick() }
        compose.onNodeWithText("Fork from here").performClick()
        assertEquals("u1", forkBefore)
    }

    @Test
    fun editAndRevertAreDisabledWhileBusy() {
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalMessageActions provides MessageActions(busy = true)) {
                    MessageItem(UserMessage(id = "u1", text = "hello"))
                }
            }
        }
        compose.onNodeWithText("hello").performTouchInput { longClick() }
        compose.onNodeWithText("Revert to here").assertIsNotEnabled()
        compose.onNodeWithText("Edit and resend").assertIsNotEnabled()
    }

    @Test
    fun onlyTheLatestFinishedAnswerShowsTheActionRow() {
        var retried = 0
        val answer =
            AssistantMessage(
                id = "a1",
                time = MessageTime(created = 1_000, completed = 3_500),
                content = listOf(TextPart(text = "Done.")),
            )
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalMessageActions provides MessageActions(onRetry = { if (it == "a1") retried++ })) {
                    MessageItem(answer, latest = true)
                }
            }
        }
        compose.onNodeWithContentDescription("Retry").performClick()
        assertEquals(1, retried)
        compose.onNodeWithText("2.5s").assertExists()
    }

    @Test
    fun `assistant footer actions are 32dp borderless icon buttons`() {
        var colors: androidx.compose.material3.IconButtonColors? = null
        val message =
            AssistantMessage(
                id = "a-footer",
                time = MessageTime(created = 1_000, completed = 2_500),
                content = listOf(TextPart(text = "Done")),
            )
        compose.setContent {
            OpenCodeTheme {
                colors = assistantFooterButtonColors()
                AssistantFooter(message, onCopy = {})
            }
        }
        compose.waitForIdle()
        assertEquals(Color.Transparent, colors!!.containerColor)
        val density = compose.density.density
        listOf("Copy", "Retry", "Fork").forEach { label ->
            val node = compose.onNodeWithContentDescription(label).fetchSemanticsNode()
            assertEquals("$label height", 32f, node.size.height / density, 0.5f)
            val icon = compose.onNodeWithContentDescription(label, useUnmergedTree = true).fetchSemanticsNode()
            assertEquals("$label icon", 18f, icon.size.height / density, 0.5f)
        }
    }

    private fun showFooter(fontScale: Float) {
        val message =
            AssistantMessage(
                id = "a-cost",
                time = MessageTime(created = 1_000, completed = 12_500),
                model = ModelRef(id = "provider/very-long-model-name", providerID = "provider"),
                cost = 0.1234,
                content = listOf(TextPart(text = "Done")),
            )
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f, fontScale),
                    LocalModelNames provides mapOf("provider/very-long-model-name" to "A Very Long Model Name"),
                ) {
                    Box(Modifier.width(384.dp)) { AssistantFooter(message, onCopy = {}) }
                }
            }
        }
    }

    @Test
    fun `assistant meta keeps the cost at 384dp`() {
        showFooter(1f)
        compose.onNodeWithText("$0.1234", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `assistant meta keeps the cost at 200 percent font`() {
        showFooter(2f)
        compose.onNodeWithText("$0.1234", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }
}
