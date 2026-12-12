package dev.eightsix.opencode.core.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OcMarkdownTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun rendersTableCells() {
        compose.setContent { OpenCodeTheme { OcMarkdown("| Name | Size |\n| --- | --- |\n| a.kt | 12 |") } }
        compose.onNodeWithText("Name").assertExists()
        compose.onNodeWithText("a.kt").assertExists()
        compose.onNodeWithText("12").assertExists()
    }

    @Test
    fun rendersTaskListMarkers() {
        compose.setContent { OpenCodeTheme { OcMarkdown("- [x] done\n- [ ] todo") } }
        compose.onNodeWithText("☑").assertExists()
        compose.onNodeWithText("☐").assertExists()
    }
}
