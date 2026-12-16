package dev.eightsix.opencode.feature.session

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.LinkAnnotation
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.ReasoningPart
import dev.eightsix.opencode.core.ui.ocMonoFamily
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
class ReasoningMarkdownTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun reasoningRendersCodeSpansAndAutolinks() {
        compose.setContent {
            OpenCodeTheme {
                MessageItem(
                    AssistantMessage(
                        id = "a1",
                        content = listOf(ReasoningPart(text = "Track `sourceFacts` and see https://opencode.ai for docs")),
                    ),
                )
            }
        }
        val node = compose.onNode(hasText("sourceFacts", substring = true)).fetchSemanticsNode()
        val text = node.config[SemanticsProperties.Text].first()
        assertFalse(text.text.contains('`'))
        val code = text.spanStyles.filter { it.item.fontFamily == ocMonoFamily() }.map { text.text.substring(it.start, it.end) }
        assertEquals(listOf("sourceFacts"), code)
        val urls = text.getLinkAnnotations(0, text.length).map { (it.item as LinkAnnotation.Url).url }
        assertTrue(urls.contains("https://opencode.ai"))
    }
}
