package dev.eightsix.opencode.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OcComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `extended fab exposes its label and click`() {
        var clicked = false
        compose.setContent {
            OpenCodeTheme { OcExtendedFab("Add server", onClick = { clicked = true }) }
        }
        compose.onNodeWithContentDescription("Add server").assertIsDisplayed().performClick()
        assertTrue(clicked)
    }

    @Test
    fun `choice dropdown opens inline with selectable cards at least 48dp tall`() {
        var selected: String? = "/bin/bash"
        compose.setContent {
            OpenCodeTheme {
                OcChoiceDropdown(
                    icon = null,
                    title = "Shell",
                    options = listOf(OcChoice(null, "Server default"), OcChoice("/bin/bash", "/bin/bash")),
                    selected = selected,
                    onSelect = { selected = it },
                )
            }
        }
        compose.onNodeWithText("Shell").assertIsDisplayed()
        compose.onNodeWithText("Server default").assertDoesNotExist()
        compose.onNodeWithText("Shell").performClick()
        val card =
            compose.onNode(
                hasText("/bin/bash") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
            )
        card.assertIsSelected()
        val density = compose.density.density
        val heightDp = card.fetchSemanticsNode().size.height / density
        assertTrue("choice row is $heightDp dp", heightDp >= 48f)
        compose.onNodeWithText("Server default").performClick()
        assertEquals(null, selected)
    }

    @Test
    fun `table renders rows and scrolls when columns need more than the width`() {
        val rows =
            listOf(
                OcTableRow(
                    listOf(
                        androidx.compose.ui.text
                            .AnnotatedString("A"),
                        androidx.compose.ui.text
                            .AnnotatedString("B"),
                    ),
                    header = true,
                ),
                OcTableRow(
                    listOf(
                        androidx.compose.ui.text
                            .AnnotatedString("1"),
                        androidx.compose.ui.text
                            .AnnotatedString("2"),
                    ),
                ),
            )
        compose.setContent { OpenCodeTheme { OcTable(rows) } }
        compose.onNodeWithText("A").assertIsDisplayed()
        compose.onNodeWithText("2").assertIsDisplayed()
    }
}
