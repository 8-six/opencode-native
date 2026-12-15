package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.FsEntry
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
class FilesUiTest {
    @get:Rule
    val compose = createComposeRule()

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    @Test
    fun `changed folder row draws exactly one dot`() {
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalTranscriptList provides rememberLazyListState()) {
                    TreeRow(
                        entry = FsEntry(path = "src", type = "directory"),
                        depth = 0,
                        expanded = false,
                        loading = false,
                        status = null,
                        directoryStatus = "modified",
                        onClick = {},
                    )
                }
            }
        }
        compose.onAllNodesWithTag("tree-row-dot", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun `binary file preview shows the empty state`() {
        val preview = FilePreview(FsEntry(path = "image.png"), binary = true, loading = false)
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalTranscriptList provides rememberLazyListState()) {
                    PreviewPane(preview, onBack = {}, onRetry = {})
                }
            }
        }
        compose.onNodeWithText(string(R.string.files_binary)).assertIsDisplayed()
        compose.onAllNodesWithTag("oc-empty-state-icon").assertCountEquals(1)
    }

    @Test
    fun `empty file preview shows the empty state`() {
        val preview = FilePreview(FsEntry(path = "empty.txt"), text = "", loading = false)
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalTranscriptList provides rememberLazyListState()) {
                    PreviewPane(preview, onBack = {}, onRetry = {})
                }
            }
        }
        compose.onNodeWithText(string(R.string.files_empty_file)).assertIsDisplayed()
        compose.onAllNodesWithTag("oc-empty-state-icon").assertCountEquals(1)
    }

    @Test
    fun `tool file path outside the session base is rejected`() {
        assertEquals("src/a.kt", toolFileRelativePath("/work", "/work/src/a.kt"))
        assertEquals("src/a.kt", toolFileRelativePath("/work/", "./src/a.kt"))
        assertNull(toolFileRelativePath("/work", "/etc/passwd"))
        assertNull(toolFileRelativePath("/work", "/workspace/src/a.kt"))
    }
}
