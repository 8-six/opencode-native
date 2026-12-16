package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.data.session.TranscriptState
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.model.FormOption
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.UserMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FollowModeTest {
    @get:Rule
    val compose = createComposeRule()

    private val label: String
        get() = RuntimeEnvironment.getApplication().getString(R.string.session_jump_to_latest)

    private fun newLabel(count: Int): String =
        RuntimeEnvironment.getApplication().resources.getQuantityString(R.plurals.session_new_messages, count, count)

    private fun messages(count: Int): List<Message> =
        (0 until count).map { index -> UserMessage(id = "msg_$index", text = "Message $index") }

    private fun transcript(messages: List<Message>): TranscriptState = TranscriptState(loaded = true, messages = messages)

    private fun waitForButton() {
        compose.waitUntil(2_000) {
            compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForNoButton() {
        compose.waitUntil(2_000) {
            compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun buttonConfig() = compose.onNodeWithContentDescription(label).fetchSemanticsNode().config

    @Test
    fun scrolledUpShowsJumpButtonCountsNewMessagesAndReturnsToLatest() {
        val state = mutableStateOf(transcript(messages(20)))
        val question = mutableStateOf<FormInfo?>(null)
        lateinit var list: LazyListState
        compose.setContent {
            list = rememberLazyListState()
            TestTranscript(state.value, list, question.value)
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription(label).assertDoesNotExist()

        compose.onNodeWithTag("transcript").performTouchInput { swipeDown(startY = 150f, endY = 850f, durationMillis = 200) }
        compose.waitForIdle()
        waitForButton()
        compose.onNodeWithContentDescription(label).assertIsDisplayed()
        assertEquals(Role.Button, buttonConfig()[SemanticsProperties.Role])
        val anchor =
            list.layoutInfo.visibleItemsInfo
                .first()
                .key

        compose.runOnIdle { state.value = transcript(messages(21)) }
        compose.waitForIdle()
        assertEquals(
            anchor,
            list.layoutInfo.visibleItemsInfo
                .first()
                .key,
        )
        assertEquals(newLabel(1), buttonConfig()[SemanticsProperties.StateDescription])

        compose.runOnIdle { state.value = transcript(messages(22)) }
        compose.waitForIdle()
        assertEquals(newLabel(2), buttonConfig()[SemanticsProperties.StateDescription])

        compose.onNodeWithContentDescription(label).performClick()
        compose.waitUntil(2_000) { list.firstVisibleItemIndex == 0 }
        waitForNoButton()
        assertEquals(0, list.firstVisibleItemIndex)
        assertEquals(0, list.firstVisibleItemScrollOffset)
    }

    @Test
    fun newMessagesKeepListPinnedWhileFollowing() {
        val state = mutableStateOf(transcript(messages(20)))
        val question = mutableStateOf<FormInfo?>(null)
        lateinit var list: LazyListState
        compose.setContent {
            list = rememberLazyListState()
            TestTranscript(state.value, list, question.value)
        }
        compose.waitForIdle()
        assertEquals(0, list.firstVisibleItemIndex)

        compose.runOnIdle { state.value = transcript(messages(21)) }
        compose.waitForIdle()
        assertEquals(0, list.firstVisibleItemIndex)
        assertEquals(0, list.firstVisibleItemScrollOffset)

        compose.runOnIdle { state.value = transcript(messages(22)) }
        compose.waitForIdle()
        assertEquals(0, list.firstVisibleItemIndex)
        compose.onNodeWithContentDescription(label).assertDoesNotExist()
    }

    @Test
    fun growingLastMessageStaysPinnedWhileFollowing() {
        val state = mutableStateOf(transcript(messages(20)))
        val question = mutableStateOf<FormInfo?>(null)
        lateinit var list: LazyListState
        compose.setContent {
            list = rememberLazyListState()
            TestTranscript(state.value, list, question.value)
        }
        compose.waitForIdle()
        compose.runOnIdle {
            state.value =
                transcript(
                    messages(19) +
                        UserMessage(id = "msg_19", text = (1..40).joinToString("\n") { "Growing line $it" }),
                )
        }
        compose.waitForIdle()
        assertEquals(0, list.firstVisibleItemIndex)
        compose.onNodeWithContentDescription(label).assertDoesNotExist()
    }

    @Test
    fun dragUpDuringStreamingGrowthCancelsAutoScrollAndShowsJumpButton() {
        val state = mutableStateOf(transcript(messages(20)))
        val question = mutableStateOf<FormInfo?>(null)
        lateinit var list: LazyListState
        compose.setContent {
            list = rememberLazyListState()
            TestTranscript(state.value, list, question.value)
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { state.value = transcript(messages(21)) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("transcript").performTouchInput { swipeDown(startY = 150f, endY = 850f, durationMillis = 200) }
        compose.mainClock.advanceTimeBy(400)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertTrue("expected list to leave the end: index=" + list.firstVisibleItemIndex, list.firstVisibleItemIndex > 0)
        waitForButton()
        compose.onNodeWithContentDescription(label).assertIsDisplayed()
    }

    @Test
    fun newQuestionOnlyPullsWhenFollowing() {
        val state = mutableStateOf(transcript(messages(20)))
        val question = mutableStateOf<FormInfo?>(null)
        lateinit var list: LazyListState
        compose.setContent {
            list = rememberLazyListState()
            TestTranscript(state.value, list, question.value)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("transcript").performTouchInput { swipeDown(startY = 150f, endY = 850f, durationMillis = 200) }
        compose.waitForIdle()
        waitForButton()

        val form =
            FormInfo(
                id = "q1",
                title = "Pick one",
                fields = listOf(FormField(key = "answer", options = listOf(FormOption("a", "A")))),
            )
        compose.runOnIdle { question.value = form }
        compose.waitForIdle()
        assertTrue(list.firstVisibleItemIndex > 0)
        compose.onNodeWithText("Needs your answer", useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithContentDescription(label).performClick()
        compose.waitUntil(2_000) { list.firstVisibleItemIndex == 0 }
        compose.waitForIdle()
        compose.onNodeWithText("Needs your answer", useUnmergedTree = true).assertIsDisplayed()

        compose.runOnIdle { question.value = form.copy(id = "q2", title = "Pick two") }
        compose.waitForIdle()
        assertEquals(0, list.firstVisibleItemIndex)
        compose.onNodeWithText("Needs your answer", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun growingLastAssistantTextStaysPinnedWhileFollowing() {
        val state =
            mutableStateOf(
                transcript(
                    messages(19) +
                        AssistantMessage(id = "a_1", content = listOf(TextPart(text = "First line"))),
                ),
            )
        val question = mutableStateOf<FormInfo?>(null)
        lateinit var list: LazyListState
        compose.setContent {
            list = rememberLazyListState()
            TestTranscript(state.value, list, question.value)
        }
        compose.waitForIdle()
        compose.runOnIdle {
            state.value =
                transcript(
                    messages(19) +
                        AssistantMessage(
                            id = "a_1",
                            content = listOf(TextPart(text = (1..40).joinToString("\n") { "Streamed line $it" })),
                        ),
                )
        }
        compose.waitForIdle()
        assertEquals(0, list.firstVisibleItemIndex)
        compose.onNodeWithContentDescription(label).assertDoesNotExist()
    }

    @Test
    fun newMessagesDuringAnimatedScrollStayPinned() {
        val state = mutableStateOf(transcript(messages(20)))
        val question = mutableStateOf<FormInfo?>(null)
        lateinit var list: LazyListState
        compose.setContent {
            list = rememberLazyListState()
            TestTranscript(state.value, list, question.value, reduceMotion = false)
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { state.value = transcript(messages(21)) }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { state.value = transcript(messages(22)) }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { state.value = transcript(messages(23)) }
        compose.mainClock.advanceTimeBy(1_500)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(0, list.firstVisibleItemIndex)
        assertEquals(0, list.firstVisibleItemScrollOffset)
        compose.onNodeWithContentDescription(label).assertDoesNotExist()
    }
}

@Composable
private fun TestTranscript(
    state: TranscriptState,
    list: LazyListState,
    questionForm: FormInfo?,
    reduceMotion: Boolean = true,
) {
    OpenCodeTheme {
        Box(Modifier.size(320.dp, 360.dp)) {
            Transcript(
                state = state,
                list = list,
                bottomInset = 0.dp,
                onLoadOlder = {},
                questionForm = questionForm,
                reduceMotion = reduceMotion,
            )
        }
    }
}
