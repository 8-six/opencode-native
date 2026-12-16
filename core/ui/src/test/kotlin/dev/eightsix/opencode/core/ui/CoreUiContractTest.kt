package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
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
class CoreUiContractTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `unselected choice cards keep 4_5 contrast in light dark and dynamic-like schemes`() {
        val schemes =
            listOf(
                lightColorScheme(),
                darkColorScheme(),
                darkColorScheme(
                    surface = Color(0xFF1C1B1F),
                    tertiaryContainer = Color(0xFFD0BCFF),
                    secondaryContainer = Color(0xFF4A4458),
                ),
            )
        for (scheme in schemes) {
            val tints = listOf(scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainerHighest, scheme.primaryContainer)
            for (tint in tints) {
                val bg = choiceCardBackground(tint, scheme, selected = false)
                val fg = choiceContentColor(bg, scheme)
                assertTrue("contrast is " + contrastRatio(fg, bg), contrastRatio(fg, bg) >= 4.5f)
            }
        }
    }

    @Test
    fun `choice dropdown state description comes from resources and works with reduced motion`() {
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    OcChoiceDropdown(
                        icon = null,
                        title = "Shell",
                        options = listOf(OcChoice("/bin/sh", "/bin/sh")),
                        selected = "/bin/sh",
                        onSelect = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Shell").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "collapsed"),
        )
        compose.onNodeWithText("Shell").performClick()
        compose.onNodeWithText("Shell").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "expanded"),
        )
        compose.onNode(hasText("/bin/sh") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).assertIsDisplayed()
    }

    @Test
    fun `wide code block scrolls horizontally`() {
        val long = "x".repeat(400)
        compose.setContent {
            OpenCodeTheme {
                Box(Modifier.width(200.dp)) {
                    OcCodeBlock(long)
                }
            }
        }
        val scrollNode =
            compose.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange),
                useUnmergedTree = true,
            )
        val range = scrollNode.fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange]
        assertTrue("max scroll is " + range.maxValue(), range.maxValue() > 0f)
        compose.onNodeWithText(long).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        val after = scrollNode.fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange].value()
        assertTrue("scroll value is $after", after > 0f)
    }

    @Test
    fun `full height code block scrolls vertically`() {
        val long = (1..200).joinToString("\n") { "line $it" }
        compose.setContent {
            OpenCodeTheme {
                Box(Modifier.size(300.dp)) {
                    OcCodeBlock(long, Modifier.fillMaxSize(), fillHeight = true)
                }
            }
        }
        val scrollNode =
            compose.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
                useUnmergedTree = true,
            )
        val range = scrollNode.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("max scroll is " + range.maxValue(), range.maxValue() > 0f)
    }

    @Test
    fun `code block line numbers count normalized text`() {
        compose.setContent { OpenCodeTheme { OcCodeBlock("a\nb\n", lineNumbers = true) } }
        compose.onNodeWithText("1\n2").assertIsDisplayed()
    }

    @Test
    fun `code block collapse shows show all and expands`() {
        val long = (1..30).joinToString("\n") { "line" + it }
        compose.setContent { OpenCodeTheme { OcCodeBlock(long, collapseAfter = 20, maxHeight = 160.dp) } }
        compose.onNodeWithText("line30", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Show all").assertIsDisplayed().performClick()
        compose.onNodeWithText("line30", substring = true).assertExists()
    }

    @Test
    fun `diff view keeps hunk and metadata unchanged and shows gutter and header`() {
        compose.setContent {
            OpenCodeTheme {
                OcDiffView(
                    lines = listOf("@@ -0,0 +1,3 @@", "+one", "new file mode 100644"),
                    lineNumbers = listOf(null to null, 5 to 7, null to null),
                    header = "src/file.kt",
                )
            }
        }
        compose.onNodeWithText("src/file.kt").assertIsDisplayed()
        compose.onNodeWithText("@@ -0,0 +1,3 @@").assertIsDisplayed()
        compose.onNodeWithText("new file mode 100644").assertIsDisplayed()
        compose.onNodeWithText("@ @ -0,0 +1,3 @@").assertDoesNotExist()
        compose.onNodeWithText("5").assertIsDisplayed()
        compose.onNodeWithText("7").assertIsDisplayed()
    }

    @Test
    fun `narrow table overflows horizontally with more columns`() {
        val rows =
            listOf(
                OcTableRow(
                    listOf("A", "B", "C", "D").map {
                        androidx.compose.ui.text
                            .AnnotatedString(it)
                    },
                    header = true,
                ),
                OcTableRow(
                    listOf("1", "2", "3", "4").map {
                        androidx.compose.ui.text
                            .AnnotatedString(it)
                    },
                ),
            )
        lateinit var state: ScrollState
        compose.setContent {
            OpenCodeTheme {
                Box(Modifier.width(200.dp)) {
                    state = rememberScrollState()
                    OcTable(rows, scrollState = state)
                }
            }
        }
        compose.waitForIdle()
        assertTrue("scroll max is " + state.maxValue, state.maxValue > 0)
    }

    @Test
    fun `empty and error states expose title body and actions`() {
        var retried = false
        var detailed = false
        compose.setContent {
            OpenCodeTheme {
                OcEmptyState(
                    icon = OcIcons.Chat,
                    text = "Nothing yet",
                    title = "No chats",
                    body = "Start a new session",
                    actionLabel = "New session",
                    onAction = {},
                    secondaryLabel = "Learn more",
                    onSecondary = {},
                )
                OcErrorState(
                    title = "Offline",
                    body = "Cannot reach the server",
                    onRetry = { retried = true },
                    detailsLabel = "Details",
                    onDetails = { detailed = true },
                )
            }
        }
        compose.onNodeWithText("No chats").assertIsDisplayed()
        compose.onNodeWithText("Start a new session").assertIsDisplayed()
        compose.onNodeWithText("New session").assertIsDisplayed()
        compose.onNodeWithText("Learn more").assertIsDisplayed()
        compose.onNodeWithText("Offline").assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("Details").performClick()
        assertTrue(retried)
        assertTrue(detailed)
    }

    @Test
    fun `destructive confirm uses error container and button variants render`() {
        val scheme = darkColorScheme()
        var colors: androidx.compose.material3.ButtonColors? = null
        var normal: androidx.compose.material3.ButtonColors? = null
        compose.setContent {
            OpenCodeTheme {
                colors = confirmButtonColors(true, scheme)
                normal = confirmButtonColors(false, scheme)
                OcButton(onClick = {}, variant = OcButtonVariant.Filled) { androidx.compose.material3.Text("Filled") }
                OcButton(onClick = {}, variant = OcButtonVariant.Tonal) { androidx.compose.material3.Text("Tonal") }
                OcButton(onClick = {}, variant = OcButtonVariant.Outlined) { androidx.compose.material3.Text("Outlined") }
            }
        }
        compose.onNodeWithText("Filled").assertIsDisplayed()
        compose.onNodeWithText("Tonal").assertIsDisplayed()
        compose.onNodeWithText("Outlined").assertIsDisplayed()
        assertEquals(scheme.errorContainer, colors!!.containerColor)
        assertEquals(scheme.onErrorContainer, colors!!.contentColor)
        assertTrue(normal!!.containerColor != scheme.errorContainer)
    }

    @Test
    fun `catalog components render`() {
        compose.setContent {
            OpenCodeTheme {
                OcLoading()
                OcProgress(0.4f)
                OcProgress(0.4f, circular = true)
                OcStatCard("Cost", "$0.12", supporting = "today")
                OcToolRow(OcIcons.Terminal, "bash", "ls -la", onClick = {})
                OcIconAction(OcIcons.Menu, "Open navigation", onClick = {})
            }
        }
        compose.onNodeWithText("Cost").assertIsDisplayed()
        compose.onNodeWithText("$0.12").assertIsDisplayed()
        compose.onNodeWithText("bash").assertIsDisplayed()
        compose.onNodeWithText("ls -la").assertIsDisplayed()
    }
}
