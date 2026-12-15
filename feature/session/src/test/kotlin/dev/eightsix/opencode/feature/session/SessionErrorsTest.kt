package dev.eightsix.opencode.feature.session

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.IdleMessage
import dev.eightsix.opencode.core.model.StructuredError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SessionErrorsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `known provider errors get a title and a fix, unknown ones none`() {
        assertEquals(ErrorFix.SwitchModel, errorInfo("provider.free-limit")?.fix)
        assertEquals(ErrorFix.Retry, errorInfo("provider.rate-limit")?.fix)
        assertEquals(ErrorFix.Providers, errorInfo("provider.auth")?.fix)
        assertNull(errorInfo("unknown"))
        assertNull(errorInfo(null))
    }

    @Test
    fun `free limit card shows a readable title and switches model`() {
        var switched = 0
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalMessageActions provides MessageActions(onSwitchModel = { switched++ })) {
                    SessionErrorCard(StructuredError("provider.free-limit", "Free usage limit reached."), "Error", "m1")
                }
            }
        }
        compose.onNodeWithText("Free limit reached").assertExists()
        compose.onNodeWithText("Copy error").assertExists()
        compose.onNodeWithText("Switch model").performClick()
        assertEquals(1, switched)
    }

    @Test
    fun `failed run marker is dropped when the answer already shows the same error`() {
        val error = StructuredError("provider.free-limit", "Free usage limit reached.")
        val assistant = AssistantMessage(id = "a", error = error)
        val idle = IdleMessage(id = "i", outcome = "failed", error = error)
        val other = IdleMessage(id = "j", outcome = "failed", error = StructuredError("provider.auth", "Bad key"))
        assertEquals(listOf("a"), withoutDuplicateInterruptedMarkers(listOf(assistant, idle)).map { it.id })
        assertEquals(listOf("a", "j"), withoutDuplicateInterruptedMarkers(listOf(assistant, other)).map { it.id })
    }
}
