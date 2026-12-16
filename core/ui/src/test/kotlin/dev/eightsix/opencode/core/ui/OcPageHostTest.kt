package dev.eightsix.opencode.core.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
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
class OcPageHostTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pageChangeAnimatesBothPagesThenSettles() {
        val page = mutableStateOf<String?>(null)
        compose.setContent {
            OpenCodeTheme {
                OcPageHost(page.value, depth = { if (it == null) 0 else 1 }) { Text(it ?: "Index") }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { page.value = "Appearance" }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        // Mid-transition: the old page is still leaving while the new one enters.
        compose.onNodeWithText("Index").assertExists()
        compose.onNodeWithText("Appearance").assertExists()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Index").assertDoesNotExist()
        compose.onNodeWithText("Appearance").assertExists()
    }

    @Test
    fun popTransitionMirrorsPush() {
        val page = mutableStateOf<String>("Appearance")
        compose.setContent {
            OpenCodeTheme {
                OcPageHost(page.value, depth = { if (it == "Index") 0 else 1 }) { Text(it) }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { page.value = "Index" }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Appearance").assertExists()
        compose.onNodeWithText("Index").assertExists()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Appearance").assertDoesNotExist()
        compose.onNodeWithText("Index").assertExists()
    }
}
