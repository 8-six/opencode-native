package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.IdleMessage
import dev.eightsix.opencode.core.model.StructuredError
import dev.eightsix.opencode.core.model.ToolContent
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import dev.eightsix.opencode.core.ui.LocalPathOpener
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ToolCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun expandingAndCollapsingShowsHeaderAndBody() {
        val tool =
            ToolPart(
                id = "write",
                name = "write",
                state = ToolState.Completed(input = buildJsonObject { put("content", "example body") }),
            )
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(LocalTranscriptList provides list) {
                    LazyColumn(Modifier.height(240.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Write", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Write", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("example body", substring = true, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Write", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("example body", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `read without output shows its arguments when expanded`() {
        // Code Mode reports only the input of the calls inside "execute".
        val tool =
            ToolPart(
                id = "read",
                name = "read",
                state = ToolState.Completed(input = buildJsonObject { put("path", "src/hello.txt") }),
            )
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(LocalTranscriptList provides list) {
                    LazyColumn(Modifier.height(240.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Read", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("path: src/hello.txt", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `running bash card shows streamed metadata output`() {
        val tool =
            ToolPart(
                id = "bash-live",
                name = "bash",
                state =
                    ToolState.Running(
                        input = buildJsonObject { put("command", "echo hi") },
                        metadata = buildJsonObject { put("output", "live output line") },
                    ),
            )
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(LocalTranscriptList provides list) {
                    LazyColumn(Modifier.height(240.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Bash", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("live output line", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `read without output loads the file preview only when expanded`() {
        val tool =
            ToolPart(
                id = "read-lazy",
                name = "read",
                state = ToolState.Completed(input = buildJsonObject { put("path", "src/hello.txt") }),
            )
        var requested: String? = null
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(
                    LocalTranscriptList provides list,
                    LocalToolFileReader provides { path ->
                        requested = path
                        "hello from the file"
                    },
                ) {
                    LazyColumn(Modifier.height(400.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.waitForIdle()
        assertEquals(null, requested)
        compose.onNodeWithText("Read", useUnmergedTree = true).performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("hello from the file", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("src/hello.txt", requested)
        compose.onNodeWithText("hello from the file", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `interrupted tool renders the quiet session interrupted divider`() {
        val tool =
            ToolPart(
                id = "wait",
                name = "wait",
                state =
                    ToolState.Error(
                        error = StructuredError(type = "tool.execution", message = "Step interrupted"),
                        metadata = buildJsonObject { put("interrupted", true) },
                    ),
            )
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(LocalTranscriptList provides list) {
                    LazyColumn(Modifier.height(240.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Session interrupted", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Wait", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Step interrupted", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `interrupted assistant turn keeps a single divider after idle dedupe`() {
        val tool =
            ToolPart(
                id = "wait",
                name = "wait",
                state =
                    ToolState.Error(
                        error = StructuredError(type = "tool.execution", message = "Command interrupted by the user"),
                        metadata = buildJsonObject { put("interrupted", true) },
                    ),
            )
        val assistant =
            AssistantMessage(
                id = "msg_assistant",
                content = listOf(tool),
                error = StructuredError(type = "aborted", message = "Step interrupted"),
            )
        val idle = IdleMessage(id = "msg_idle", outcome = "interrupted")
        assertTrue(hasInterruptedAssistant(assistant))
        assertEquals(listOf("msg_assistant"), withoutDuplicateInterruptedMarkers(listOf(assistant, idle)).map { it.id })
    }

    @Test
    fun readImageDescriptorShowsPreviewInsteadOfRawJson() {
        val png =
            java.util.Base64
                .getDecoder()
                .decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=")
        val tool =
            ToolPart(
                id = "read-image",
                name = "read",
                state =
                    ToolState.Completed(
                        content =
                            listOf(
                                ToolContent.Text("""{"type":"media","mime":"image/png","name":"syntax-diff.png","uri":"media:abc"}"""),
                            ),
                    ),
            )
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(
                    LocalTranscriptList provides list,
                    LocalToolMediaLoader provides { png },
                ) {
                    LazyColumn(Modifier.height(400.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Read", useUnmergedTree = true).performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("syntax-diff.png").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("syntax-diff.png").assertIsDisplayed()
        compose.onNodeWithText("\"type\":\"media\"", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `completed bash card shows metadata output when content is empty`() {
        val tool =
            ToolPart(
                id = "bash-done",
                name = "bash",
                state =
                    ToolState.Completed(
                        metadata = buildJsonObject { put("output", "finished output line") },
                    ),
            )
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(LocalTranscriptList provides list) {
                    LazyColumn(Modifier.height(400.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Bash", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("finished output line", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `error bash card shows metadata output when content is empty`() {
        val tool =
            ToolPart(
                id = "bash-error",
                name = "bash",
                state =
                    ToolState.Error(
                        error = StructuredError(type = "tool.execution", message = "Command failed"),
                        metadata = buildJsonObject { put("output", "failed output line") },
                    ),
            )
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(LocalTranscriptList provides list) {
                    LazyColumn(Modifier.height(400.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Bash", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("failed output line", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `error read card does not call the file reader`() {
        val tool =
            ToolPart(
                id = "read-error",
                name = "read",
                state =
                    ToolState.Error(
                        error = StructuredError(type = "tool.execution", message = "Denied"),
                        input = buildJsonObject { put("path", "secret.txt") },
                    ),
            )
        var calls = 0
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(
                    LocalTranscriptList provides list,
                    LocalToolFileReader provides {
                        calls++
                        "should not be read"
                    },
                ) {
                    LazyColumn(Modifier.height(400.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Read", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertEquals(0, calls)
        compose.onNodeWithText("Denied", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `read preview shows first 40 numbered lines and open file, keeping the reader stable across recomposition`() {
        val lines = (1..100).joinToString("\n") { "line $it" }
        val tool =
            ToolPart(
                id = "read-long",
                name = "read",
                state = ToolState.Completed(input = buildJsonObject { put("path", "src/long.txt") }),
            )
        var calls = 0
        var opened: String? = null
        val tick = mutableIntStateOf(0)
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(
                    LocalTranscriptList provides list,
                    LocalToolFileReader provides {
                        calls++
                        delay(30)
                        lines
                    },
                    LocalPathOpener provides { opened = it },
                ) {
                    LazyColumn(Modifier.height(1800.dp), state = list, reverseLayout = true) {
                        item {
                            Text("tick " + tick.value)
                            ToolCard(tool)
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Read", useUnmergedTree = true).performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("line 40", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, calls)
        compose.onNodeWithText((1..40).joinToString("\n"), useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText((1..41).joinToString("\n"), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Open file").assertIsDisplayed()
        compose.runOnIdle { tick.value = 1 }
        compose.waitForIdle()
        assertEquals(1, calls)
        compose.onNodeWithText("Open file").performClick()
        assertEquals("src/long.txt", opened)
    }

    @Test
    fun `write preview renders code without diff markers`() {
        val tool =
            ToolPart(
                id = "write-code",
                name = "write",
                state =
                    ToolState.Completed(
                        input =
                            buildJsonObject {
                                put("path", "src/Main.kt")
                                put("content", "fun main() = Unit")
                            },
                    ),
            )
        var opened: String? = null
        compose.setContent {
            OpenCodeTheme {
                val list = rememberLazyListState()
                CompositionLocalProvider(
                    LocalTranscriptList provides list,
                    LocalPathOpener provides { opened = it },
                ) {
                    LazyColumn(Modifier.height(400.dp), state = list, reverseLayout = true) {
                        item { ToolCard(tool) }
                    }
                }
            }
        }
        compose.onNodeWithText("Write", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("fun main() = Unit", substring = true, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("+fun main() = Unit", substring = true, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Open file").performClick()
        assertEquals("src/Main.kt", opened)
    }

    @Test
    fun `detailed tool sheet opens with scrollable body`() {
        val tool =
            ToolPart(
                id = "bash-sheet",
                name = "bash",
                state =
                    ToolState.Completed(
                        input =
                            kotlinx.serialization.json.buildJsonObject {
                                put("command", kotlinx.serialization.json.JsonPrimitive("ls"))
                            },
                        content =
                            listOf(
                                dev.eightsix.opencode.core.model.ToolContent
                                    .Text("sheet output line"),
                            ),
                    ),
            )
        compose.setContent {
            OpenCodeTheme {
                CompositionLocalProvider(LocalToolDisplay provides ToolDisplay(slim = false, sheet = true)) {
                    ToolCard(tool)
                }
            }
        }
        compose.onNodeWithText("Bash", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("sheet output line", useUnmergedTree = true).assertIsDisplayed()
    }
}
