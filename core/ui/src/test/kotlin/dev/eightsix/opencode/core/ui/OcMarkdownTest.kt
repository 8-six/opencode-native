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

    private fun textOf(
        compose: androidx.compose.ui.test.junit4.ComposeContentTestRule,
        contains: String,
    ): androidx.compose.ui.text.AnnotatedString =
        compose
            .onNode(
                androidx.compose.ui.test
                    .hasText(contains, substring = true),
            ).fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .first()

    @Test
    fun backticksBecomeCodeSpansWithoutRawBackticks() {
        compose.setContent { OpenCodeTheme { OcMarkdown("- Track `sourceFacts` for target path: `isDownloaded`, `isOnline`") } }
        val text = textOf(compose, "sourceFacts")
        assertFalse(text.text.contains('`'))
        val code = text.spanStyles.filter { it.item.fontFamily == ocMonoFamily() }.map { text.text.substring(it.start, it.end) }
        assertEquals(listOf("sourceFacts", "isDownloaded", "isOnline"), code)
    }

    @Test
    fun bareUrlsAreAutolinked() {
        compose.setContent { OpenCodeTheme { OcMarkdown("See https://opencode.ai for docs") } }
        val text = textOf(compose, "opencode.ai")
        val urls = text.getLinkAnnotations(0, text.length).map { (it.item as androidx.compose.ui.text.LinkAnnotation.Url).url }
        assertEquals(listOf("https://opencode.ai"), urls)
    }

    @Test
    fun inlineHtmlIsKeptAsText() {
        compose.setContent { OpenCodeTheme { OcMarkdown("Press <kbd>Enter</kbd> now") } }
        compose.onNodeWithText("Press <kbd>Enter</kbd> now").assertExists()
    }
}
