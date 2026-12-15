package dev.eightsix.opencode.feature.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ServerSettingsFailureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `settings failure state shows message and retries`() {
        var retried = false
        compose.setContent { OpenCodeTheme { ServerSettingsFailure { retried = true } } }
        val body = RuntimeEnvironment.getApplication().getString(R.string.server_settings_partial)
        compose.onNodeWithText(body).assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }
}
