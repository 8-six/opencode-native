package dev.eightsix.opencode.core.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AppPrefs
import dev.eightsix.opencode.core.model.ThemeMode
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
class OcMarkdownTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun syntaxUsesAppThemeInsteadOfSystemTheme() {
        var dark = false
        compose.setContent { OpenCodeTheme(AppPrefs(themeMode = ThemeMode.Dark)) { dark = isDarkSyntaxTheme() } }
        compose.waitForIdle()
        assertTrue(dark)
    }

    @Test
    fun syntaxUsesExplicitLightTheme() {
        var dark = true
        compose.setContent { OpenCodeTheme(AppPrefs(themeMode = ThemeMode.Light)) { dark = isDarkSyntaxTheme() } }
        compose.waitForIdle()
        assertFalse(dark)
    }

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

    @Test
    fun `heading exposes heading semantics`() {
        compose.setContent { OpenCodeTheme { OcMarkdown("# Section title") } }
        compose
            .onNodeWithText("Section title")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun `link asks for confirmation before opening`() {
        val opened = mutableListOf<String>()
        val handler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened += uri
                }
            }
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalUriHandler provides handler) {
                    OcMarkdown("[Example](http://example.com)")
                }
            }
        }
        compose.onNodeWithText("Example").performClick()
        compose.waitForIdle()
        assertTrue(opened.isEmpty())
        compose.onNodeWithText("Open this link?").assertIsDisplayed()
        compose.onNodeWithText("Open").performClick()
        compose.waitForIdle()
        assertEquals(listOf("http://example.com"), opened)
    }
}
