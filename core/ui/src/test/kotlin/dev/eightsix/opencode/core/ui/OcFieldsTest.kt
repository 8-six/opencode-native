package dev.eightsix.opencode.core.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OcFieldsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun searchFieldEditsAndClears() {
        val query = mutableStateOf("")
        compose.setContent {
            OpenCodeTheme {
                OcSearchField(
                    value = query.value,
                    onValueChange = { query.value = it },
                    placeholder = "Search sessions",
                )
            }
        }
        compose.onNodeWithText("Search sessions").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("Save HAR")
        compose.waitForIdle()
        assertEquals("Save HAR", query.value)
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.waitForIdle()
        assertEquals("", query.value)
    }

    @Test
    fun buttonGroupSelectsOneOption() {
        val selected = mutableStateOf("All")
        compose.setContent {
            OpenCodeTheme {
                OcButtonGroup(
                    options =
                        listOf(
                            OcButtonGroupOption("All", "All"),
                            OcButtonGroupOption("Running", "Running"),
                            OcButtonGroupOption("Needs input", "Needs input", icon = OcIcons.Warning),
                        ),
                    selected = selected.value,
                    onSelect = { selected.value = it },
                )
            }
        }
        compose.onNodeWithText("All").assertIsOn()
        compose.onNodeWithText("Running").performClick()
        compose.waitForIdle()
        assertEquals("Running", selected.value)
        compose.onNodeWithText("Running").assertIsOn()
    }
}
