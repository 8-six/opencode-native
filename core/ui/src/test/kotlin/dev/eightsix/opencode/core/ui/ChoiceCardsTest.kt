package dev.eightsix.opencode.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChoiceCardsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun selectedAndUnselectedColorsAreSharedBySingleAndMulti() {
        val scheme = lightColorScheme()
        val tints = listOf(scheme.primaryContainer, scheme.tertiaryContainer, scheme.surfaceContainerHighest)
        for (tint in tints) {
            assertEquals(scheme.secondaryContainer, choiceCardBackground(tint, scheme, selected = true))
            assertEquals(scheme.surfaceContainerHigh, choiceCardBackground(tint, scheme, selected = false))
        }
    }

    @Test
    fun recommendedSuffixBecomesBadge() {
        compose.setContent {
            OpenCodeTheme {
                val selected = mutableStateOf("a")
                OcChoiceCards(
                    options = listOf(OcChoice("a", "Option A (Recommended)"), OcChoice("b", "Option B")),
                    selected = selected.value,
                    onSelect = { selected.value = it },
                )
            }
        }
        compose.onNodeWithText("Option A (Recommended)").assertDoesNotExist()
        compose.onNodeWithText("Option A").assertIsDisplayed()
        compose.onNodeWithText("Recommended").assertIsDisplayed()
        compose.onNodeWithTag("oc-choice-recommended", useUnmergedTree = true).assertExists()
        compose
            .onNode(
                androidx.compose.ui.test
                    .hasText("Option A") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
            ).assertIsSelected()
    }

    @Test
    fun multiChoiceUsesCheckboxSemanticsAndTrailingSlot() {
        val selected = mutableStateOf(setOf("a"))
        compose.setContent {
            OpenCodeTheme {
                OcChoiceCardsMultiple(
                    options = listOf(OcChoice("a", "A (Recommended)"), OcChoice("b", "B")),
                    selected = selected.value,
                    onToggle = { value ->
                        selected.value = if (value in selected.value) selected.value - value else selected.value + value
                    },
                    trailing = { shape ->
                        androidx.compose.material3.Surface(shape = shape) { androidx.compose.material3.Text("Own words") }
                    },
                )
            }
        }
        compose.onNodeWithText("Recommended").assertIsDisplayed()
        compose.onNodeWithText("Own words").assertIsDisplayed()
        val row =
            compose.onNode(
                androidx.compose.ui.test
                    .hasText("A") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
            )
        row.assert(
            androidx.compose.ui.test
                .isOn(),
        )
        compose.onNodeWithText("B").performClick()
        compose.waitForIdle()
        assertEquals(setOf("a", "b"), selected.value)
    }

    @Test
    fun trailingSlotUsesGroupedShape() {
        var ok = false
        compose.setContent {
            OpenCodeTheme {
                OcChoiceCards(
                    options = listOf(OcChoice("a", "A")),
                    selected = "a",
                    onSelect = {},
                    trailing = { shape ->
                        ok = shape == groupedShape(1, 2)
                    },
                )
            }
        }
        compose.waitForIdle()
        assertEquals(true, ok)
    }
}
