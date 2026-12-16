package dev.eightsix.opencode.feature.session

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AgentInfo
import dev.eightsix.opencode.core.model.ModelInfo
import dev.eightsix.opencode.core.model.ModelRef
import dev.eightsix.opencode.core.model.ModelVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ModelSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val models =
        listOf(
            ModelInfo(id = "sonnet", providerID = "anthropic", name = "Sonnet", variants = listOf(ModelVariant(id = "high"))),
            ModelInfo(id = "opus", providerID = "anthropic", name = "Opus", variants = listOf(ModelVariant(id = "high"))),
            ModelInfo(id = "gpt", providerID = "openai", name = "Gpt"),
            ModelInfo(id = "gem", providerID = "google", name = "Gem"),
        )

    private fun show(variants: Map<String, String> = emptyMap()) {
        compose.setContent {
            OpenCodeTheme {
                ModelSheetContent(
                    data = ModelSheetData(models, emptyList()),
                    current = ModelRef(id = "sonnet", providerID = "anthropic"),
                    onModel = {},
                    onEffort = { _, _ -> },
                    onDismiss = {},
                    visibility = ModelVisibility("s", emptySet(), emptySet(), variants, {}, { _, _ -> }),
                )
            }
        }
    }

    @Test
    fun defaultExpansion() {
        assertTrue(providerStartsExpanded("a", 2, null))
        assertTrue(providerStartsExpanded("a", 3, "a"))
        assertFalse(providerStartsExpanded("b", 3, "a"))
    }

    @Test
    fun noRedundantProviderNameOrDefaultLabel() {
        show()
        compose.onNodeWithText("Opus").assertExists()
        // "Claude" appears in the current card subtitle and in the section header only.
        compose.onAllNodesWithText("Claude").assertCountEquals(2)
        compose.onAllNodesWithText("Default").assertCountEquals(0)
    }

    @Test
    fun nonDefaultEffortIsShown() {
        show(mapOf("s/anthropic/opus" to "high"))
        compose.onNodeWithText("High").assertExists()
    }

    @Test
    fun onlyCurrentProviderStartsExpandedAndHeadersToggle() {
        show()
        compose.onNodeWithText("Gpt").assertDoesNotExist()
        compose.onNodeWithText("OpenAI").performClick()
        compose.onNodeWithText("Gpt").assertExists()
        compose.onNodeWithText("OpenAI").performClick()
        compose.onNodeWithText("Gpt").assertDoesNotExist()
    }

    @Test
    fun searchExpandsEverySection() {
        show()
        compose.onNodeWithText("Search models").performTextInput("ge")
        compose.onNodeWithText("Gem").assertExists()
    }

    @Test
    fun selectionUsesChoiceCardSemantics() {
        show()
        compose.onNodeWithText("Sonnet").assertIsSelected()
        compose.onNodeWithText("Opus").assertIsNotSelected()
    }

    @Test
    fun providerAndModelTrailingMenusAlignAtTheEnd() {
        show()
        val providerMenu =
            compose
                .onNodeWithContentDescription("More actions for Claude")
                .fetchSemanticsNode()
                .boundsInRoot
        val modelMenu =
            compose
                .onNodeWithContentDescription("More actions for Opus")
                .fetchSemanticsNode()
                .boundsInRoot
        val density = compose.density.density
        assertTrue(
            "provider menu right ${providerMenu.right} vs model menu right ${modelMenu.right}",
            kotlin.math.abs(providerMenu.right - modelMenu.right) <= density,
        )
        assertEquals(providerMenu.height, modelMenu.height, 1f)
    }

    @Test
    fun agentSheetSelectsTheCurrentAgentThroughChoiceCards() {
        var picked: String? = null
        compose.setContent {
            OpenCodeTheme {
                AgentSheet(
                    agents =
                        listOf(
                            AgentInfo(id = "build", name = "build", description = "Default agent"),
                            AgentInfo(id = "plan", name = "plan", description = "Plan only"),
                        ),
                    current = "build",
                    onAgent = { picked = it },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Build").assertIsSelected()
        compose.onNodeWithText("Plan").assertIsNotSelected().performClick()
        assertEquals("plan", picked)
    }
}
