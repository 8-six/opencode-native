package dev.eightsix.opencode.feature.session

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import dev.eightsix.opencode.core.data.session.TranscriptState
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.SessionStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ComposerLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun composerControlsAre36dpAndButtonsAreSquare() {
        compose.setContent {
            OpenCodeTheme {
                Composer(
                    state = TranscriptState(),
                    modelLabel = "DeepSeek V4.1 Flash",
                    variantLabel = null,
                    providerId = null,
                    agentLabel = "build",
                    onAgents = {},
                    onModels = {},
                    onSend = { _, _ -> },
                    prefill = null,
                    onPrefillUse = {},
                    attachments = emptyList(),
                    onAttachmentsChange = {},
                    onAttachTooLarge = {},
                    onStop = {},
                    onCancelQueue = {},
                    commands = emptyList(),
                    onTypeSlash = {},
                    files = emptyList(),
                    onTypeMention = {},
                    onClearMention = {},
                    onPopupChange = {},
                )
            }
        }
        val density = compose.density.density

        fun sizeOf(tag: String): Pair<Float, Float> {
            val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
            return node.size.width / density to node.size.height / density
        }
        val (attachW, attachH) = sizeOf("composer-attach")
        val (agentW, agentH) = sizeOf("composer-agent")
        val (modelW, modelH) = sizeOf("composer-model")
        val (sendW, sendH) = sizeOf("composer-send")
        assertEquals("attach height", 36f, attachH, 0.5f)
        assertEquals("agent height", 36f, agentH, 0.5f)
        assertEquals("model height", 36f, modelH, 0.5f)
        assertEquals("send height", 36f, sendH, 0.5f)
        assertEquals("attach square", attachW, attachH, 0.5f)
        assertEquals("send square", sendW, sendH, 0.5f)
        compose.onNodeWithText("Build").assertExists()
    }

    @Test
    fun enterToSendImeActionSubmitsText() {
        var sent: String? = null
        compose.setContent {
            OpenCodeTheme {
                Composer(
                    state = TranscriptState(),
                    modelLabel = "DeepSeek V4.1 Flash",
                    variantLabel = null,
                    providerId = null,
                    agentLabel = "build",
                    onAgents = {},
                    onModels = {},
                    onSend = { text, _ -> sent = text },
                    prefill = null,
                    onPrefillUse = {},
                    attachments = emptyList(),
                    onAttachmentsChange = {},
                    onAttachTooLarge = {},
                    onStop = {},
                    onCancelQueue = {},
                    commands = emptyList(),
                    onTypeSlash = {},
                    files = emptyList(),
                    onTypeMention = {},
                    onClearMention = {},
                    onPopupChange = {},
                    enterToSend = true,
                )
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("hello")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitForIdle()
        assertEquals("hello", sent)
    }

    @Test
    fun busyComposerShowsSteerOrQueueHint() {
        compose.setContent {
            OpenCodeTheme {
                Composer(
                    state = TranscriptState(status = SessionStatus("busy")),
                    modelLabel = "DeepSeek V4.1 Flash",
                    variantLabel = null,
                    providerId = null,
                    agentLabel = "build",
                    onAgents = {},
                    onModels = {},
                    onSend = { _, _ -> },
                    prefill = null,
                    onPrefillUse = {},
                    attachments = emptyList(),
                    onAttachmentsChange = {},
                    onAttachTooLarge = {},
                    onStop = {},
                    onCancelQueue = {},
                    commands = emptyList(),
                    onTypeSlash = {},
                    files = emptyList(),
                    onTypeMention = {},
                    onClearMention = {},
                    onPopupChange = {},
                )
            }
        }
        compose.onNodeWithText("Steer or queue a message…").assertExists()
    }
}
