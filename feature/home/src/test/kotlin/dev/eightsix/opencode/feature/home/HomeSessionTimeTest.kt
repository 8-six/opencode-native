package dev.eightsix.opencode.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
class HomeSessionTimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `session time stays one line at 200 percent font`() {
        val epoch = System.currentTimeMillis() - 10 * 60 * 60 * 1000L
        val expected = RuntimeEnvironment.getApplication().getString(dev.eightsix.opencode.core.ui.R.string.time_hours, 10)
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) {
                    Box(Modifier.width(36.dp)) { SessionTime(epoch) }
                }
            }
        }
        val height =
            compose
                .onNodeWithText(expected)
                .fetchSemanticsNode()
                .size.height
        assertTrue("time height at 200% was $height px", height in 1..48)
    }
}
