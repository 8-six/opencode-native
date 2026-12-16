package dev.eightsix.opencode.core.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DrawerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `drawer items keep tonal hierarchy and uniform height`() {
        var scheme: ColorScheme? = null
        var selectedBg: Color? = null
        var unselectedBg: Color? = null
        compose.setContent {
            OpenCodeTheme {
                scheme = MaterialTheme.colorScheme
                selectedBg = drawerItemBackground(true, MaterialTheme.colorScheme)
                unselectedBg = drawerItemBackground(false, MaterialTheme.colorScheme)
                OcDrawerItem(OcIcons.Chat, "Sessions", selected = true, onClick = {})
                OcDrawerItem(OcIcons.Settings, "Settings", selected = false, onClick = {})
            }
        }
        compose.waitForIdle()
        val actualScheme = requireNotNull(scheme)
        assertEquals(actualScheme.secondaryContainer, selectedBg)
        assertEquals(actualScheme.surfaceContainer, unselectedBg)
        assertNotEquals(selectedBg, unselectedBg)
        val selected = compose.onNodeWithText("Sessions").assertIsSelected().fetchSemanticsNode()
        val unselected = compose.onNodeWithText("Settings").assertIsNotSelected().fetchSemanticsNode()
        val density = compose.density.density
        val selectedHeight = selected.size.height / density
        val unselectedHeight = unselected.size.height / density
        assertEquals(unselectedHeight, selectedHeight, 0.5f)
        assertEquals(48f, selectedHeight, 0.5f)
    }
}
