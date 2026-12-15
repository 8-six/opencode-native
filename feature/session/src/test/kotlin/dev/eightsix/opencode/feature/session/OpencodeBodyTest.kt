package dev.eightsix.opencode.feature.session

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import kotlinx.serialization.json.JsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OpencodeBodyTest {
    @get:Rule val compose = createComposeRule()

    private fun show(
        name: String,
        output: String,
    ) = compose.setContent {
        OpenCodeTheme { OpencodeBody(name, JsonObject(emptyMap()), output) { Text("raw: " + it) } }
    }

    @Test
    fun `models result lists models under their provider with prices`() {
        // Shape taken from a real opencode.models call in Code Mode (trimmed to one model).
        show(
            "opencode.models",
            """{"total":22,"next":20,"providers":[{"id":"openrouter","name":"OpenRouter","models":[""" +
                """{"id":"openrouter/deepseek/deepseek-v4.1-flash-1214","name":"DeepSeek V4.1 Flash 1214",""" +
                """"variants":["none","low"],"cost":[{"input":0.1,"output":0.4}],"status":"active"}]}]}""",
        )
        compose.onNodeWithText("OpenRouter").assertExists()
        compose.onNodeWithText("DeepSeek V4.1 Flash 1214").assertExists()
        compose.onNodeWithText("deepseek/deepseek-v4.1-flash-1214").assertExists()
        compose.onNodeWithText("$0.10 / $0.40").assertExists()
    }

    @Test
    fun `session search result lists titles and snippets`() {
        show(
            "opencode_session_search",
            """{"results":[{"sessionID":"ses_1","title":"Round2 fixture","directory":"/srv/proj",""" +
                """"matches":[{"snippet":"grep for the word line"}]}]}""",
        )
        compose.onNodeWithText("Round2 fixture").assertExists()
        compose.onNodeWithText("grep for the word line").assertExists()
    }

    @Test
    fun `unknown output falls back to the raw text`() {
        show("opencode.models", "not json")
        compose.onNodeWithText("raw: not json").assertExists()
    }
}
