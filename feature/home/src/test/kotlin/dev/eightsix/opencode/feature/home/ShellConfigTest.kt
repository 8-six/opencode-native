package dev.eightsix.opencode.feature.home

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShellConfigTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `parseShells keeps path name and acceptable`() {
        val json =
            Json.parseToJsonElement(
                """[{"path":"/bin/zsh","name":"Zsh","acceptable":true},"/bin/sh",{"name":"no path"}]""",
            )
        val shells = parseShells(json)
        assertEquals(2, shells.size)
        assertEquals("/bin/zsh", shells[0].path)
        assertEquals("Zsh", shells[0].name)
        assertEquals(true, shells[0].acceptable)
        assertEquals("/bin/sh", shells[1].path)
        assertNull(shells[1].name)
        assertNull(shells[1].acceptable)
    }

    @Test
    fun `shell dropdown shows the shell name and server default`() {
        val overview =
            Overview(
                config = buildJsonObject { put("shell", "/bin/zsh") },
                shells = listOf(ShellOption("/bin/zsh", "Zsh", true)),
            )
        var selected: String? = "unset"
        compose.setContent {
            OpenCodeTheme {
                LazyColumn {
                    overviewItems(overview, onShell = { selected = it }, onExperimental = { _, _ -> })
                }
            }
        }
        compose.onNodeWithText("Shell").performClick()
        compose.onNodeWithText("Server default").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("Zsh", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertEquals("unset", selected)
        assertFalse(selected == null)
    }
}
