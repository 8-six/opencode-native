package dev.eightsix.opencode.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OcMenuTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun destructiveItemUsesErrorColor() {
        var error = Color.Unspecified
        var colors: androidx.compose.material3.MenuItemColors? = null
        compose.setContent {
            OpenCodeTheme {
                error = MaterialTheme.colorScheme.error
                colors = ocMenuItemColors(destructive = true)
            }
        }
        compose.waitForIdle()
        val resolved = colors!!
        assertEquals(error, resolved.textColor)
        assertEquals(error, resolved.leadingIconColor)
        assertEquals(error, resolved.trailingIconColor)
    }

    @Test
    fun clickingItemRunsAction() {
        var clicks = 0
        compose.setContent {
            OpenCodeTheme {
                OcMenu(expanded = true, onDismissRequest = {}) {
                    OcMenuGroup {
                        OcMenuItem("Rename", onClick = { clicks++ }, icon = OcIcons.Edit)
                    }
                    OcMenuGroup {
                        OcMenuItem("Delete", onClick = { clicks += 10 }, icon = OcIcons.Delete, destructive = true)
                    }
                }
            }
        }
        compose.onNodeWithText("Rename").performClick()
        compose.waitForIdle()
        assertEquals(1, clicks)
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()
        assertEquals(11, clicks)
    }
}
