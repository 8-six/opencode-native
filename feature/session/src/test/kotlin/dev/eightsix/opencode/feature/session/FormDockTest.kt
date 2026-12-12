package dev.eightsix.opencode.feature.session

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.model.FormOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FormDockTest {
    @get:Rule
    val compose = createComposeRule()

    private val choice =
        FormInfo(
            id = "f1",
            title = "Pick one",
            fields = listOf(FormField(key = "answer", options = listOf(FormOption("a", "A"), FormOption("b", "B")))),
        )

    @Test
    fun loneOptionQuestionSubmitsOnTap() {
        var submitted: String? = null
        compose.setContent { OpenCodeTheme { FormDock(choice, onSubmit = { submitted = it.toString() }, onDismiss = {}) } }
        compose.onNodeWithText("B").performClick()
        assertEquals("""{"answer":"b"}""", submitted)
    }

    @Test
    fun dismissInvokesCallbackWithoutSubmitting() {
        var submitted: String? = null
        var dismissed = false
        compose.setContent {
            OpenCodeTheme { FormDock(choice, onSubmit = { submitted = it.toString() }, onDismiss = { dismissed = true }) }
        }
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.form_dismiss)).performClick()
        assertEquals(true, dismissed)
        assertNull(submitted)
    }
}
