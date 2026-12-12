package dev.eightsix.opencode.feature.connect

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
class OnboardingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun startButtonInvokesCallback() {
        var started = false
        compose.setContent { OpenCodeTheme { OnboardingScreen(onScan = { started = true }, onManual = {}) } }
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.onboarding_start)).performClick()
        assertTrue(started)
    }
}
