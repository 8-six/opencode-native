package dev.eightsix.opencode.ui

import androidx.compose.ui.test.assertIsDisplayed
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
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsEmptyState() {
        compose.setContent { OpenCodeTheme(dynamicColor = false) { HomeScreen() } }
        compose.onNodeWithText("No servers yet").assertIsDisplayed()
        compose.onNodeWithText("Add server", useUnmergedTree = true).assertExists()
    }
}
