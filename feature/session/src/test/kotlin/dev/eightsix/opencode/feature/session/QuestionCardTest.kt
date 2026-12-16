package dev.eightsix.opencode.feature.session

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.model.FormOption
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuestionCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `walks one question per step and submits all answers`() {
        val form =
            FormInfo(
                id = "frm_1",
                title = "Questions",
                metadata = buildJsonObject { put("kind", "question") },
                fields =
                    listOf(
                        FormField(
                            key = "single",
                            type = "string",
                            title = "Single choice",
                            description = "Which one?",
                            required = true,
                            options =
                                listOf(
                                    FormOption("a", "Alpha", "First option"),
                                    FormOption("b", "Beta", "Second option"),
                                ),
                            custom = true,
                        ),
                        FormField(
                            key = "multi",
                            type = "multiselect",
                            title = "Multiple choice",
                            description = "Pick some",
                            required = true,
                            options = listOf(FormOption("x", "X"), FormOption("y", "Y"), FormOption("z", "Z")),
                        ),
                        FormField(
                            key = "intent",
                            type = "string",
                            title = "Your intent",
                            description = "Say it in your words",
                            required = true,
                        ),
                    ),
            )
        var submitted: JsonObject? = null
        var dismissed = false
        compose.setContent {
            OpenCodeTheme {
                QuestionCard(
                    form,
                    onSubmit = { submitted = it },
                    onDismiss = { dismissed = true },
                )
            }
        }
        compose.onNodeWithText("Single choice").assertIsDisplayed()
        compose.onNodeWithText("1 of 3").assertIsDisplayed()
        compose.onNodeWithText("Alpha").performScrollTo().performClick()
        compose.onNodeWithText("Alpha").assertIsSelected()
        compose.onNodeWithContentDescription("Next").performScrollTo().performClick()

        compose.onNodeWithText("Multiple choice").assertIsDisplayed()
        compose.onNodeWithText("2 of 3").assertIsDisplayed()
        compose.onNodeWithText("X").performScrollTo().performClick()
        compose.onNodeWithText("X").assertIsOn()
        compose.onNodeWithText("Z").performScrollTo().performClick()
        compose.onNodeWithText("Z").assertIsOn()
        compose.onNodeWithContentDescription("Next").performScrollTo().performClick()

        compose.onNodeWithText("Your intent").assertIsDisplayed()
        compose.onNodeWithText("3 of 3").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("hello")
        compose.onNodeWithContentDescription("Submit").performScrollTo().performClick()

        assertEquals(
            buildJsonObject {
                put("single", "a")
                put("multi", JsonArray(listOf(JsonPrimitive("x"), JsonPrimitive("z"))))
                put("intent", "hello")
            },
            submitted,
        )
        compose.onNodeWithContentDescription("Dismiss").performClick()
        assertEquals(true, dismissed)
    }

    @Test
    fun `parses answered question pairs from metadata`() {
        val input =
            buildJsonObject {
                put(
                    "questions",
                    JsonArray(
                        listOf(
                            buildJsonObject { put("question", "First?") },
                            buildJsonObject { put("question", "Second?") },
                        ),
                    ),
                )
            }
        val metadata =
            buildJsonObject {
                put(
                    "answers",
                    JsonArray(
                        listOf(
                            JsonArray(listOf(JsonPrimitive("Yes"))),
                            JsonArray(listOf(JsonPrimitive("A"), JsonPrimitive("B"))),
                        ),
                    ),
                )
            }
        assertEquals(
            listOf("First?" to listOf("Yes"), "Second?" to listOf("A", "B")),
            parseQuestionPairs(input, metadata),
        )
        assertNull(parseQuestionPairs(input, null))
    }

    @Test
    fun `custom row toggles the field and exposes selected radio semantics`() {
        val form =
            FormInfo(
                id = "custom-single",
                fields =
                    listOf(
                        FormField(
                            key = "answer",
                            type = "string",
                            title = "Choose",
                            options = listOf(FormOption("a", "Alpha")),
                            custom = true,
                        ),
                    ),
            )
        compose.setContent { OpenCodeTheme { QuestionCard(form, onSubmit = {}, onDismiss = {}) } }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("Answer in your own words").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("my answer")
        compose.onNodeWithTag("question-custom-single").assertIsSelected()
        compose.onNodeWithText("Answer in your own words").performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
    }

    @Test
    fun `custom multi answer exposes checked checkbox semantics`() {
        val form =
            FormInfo(
                id = "custom-multi",
                fields =
                    listOf(
                        FormField(
                            key = "answer",
                            type = "multiselect",
                            title = "Choose many",
                            options = listOf(FormOption("a", "Alpha")),
                            custom = true,
                        ),
                    ),
            )
        compose.setContent { OpenCodeTheme { QuestionCard(form, onSubmit = {}, onDismiss = {}) } }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("Answer in your own words").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("my answer")
        compose.onNodeWithTag("question-custom-multi").assertIsOn()
    }

    @Test
    fun `next and submit are disabled until the step has an answer`() {
        val single =
            FormInfo(
                id = "disabled-single",
                fields =
                    listOf(
                        FormField(
                            key = "answer",
                            type = "string",
                            title = "Choose",
                            options = listOf(FormOption("a", "Alpha"), FormOption("b", "Beta")),
                        ),
                    ),
            )
        compose.setContent { OpenCodeTheme { QuestionCard(single, onSubmit = {}, onDismiss = {}) } }
        compose.onNodeWithContentDescription("Submit").assertIsNotEnabled()
        compose.onNodeWithText("Alpha").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Submit").assertIsEnabled()
    }

    @Test
    fun `multi next is disabled until an option is selected`() {
        val multi =
            FormInfo(
                id = "disabled-multi",
                fields =
                    listOf(
                        FormField(
                            key = "answer",
                            type = "multiselect",
                            title = "Choose many",
                            options = listOf(FormOption("a", "Alpha")),
                        ),
                    ),
            )
        compose.setContent { OpenCodeTheme { QuestionCard(multi, onSubmit = {}, onDismiss = {}) } }
        compose.onNodeWithContentDescription("Submit").assertIsNotEnabled()
        compose.onNodeWithText("Alpha").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Submit").assertIsEnabled()
    }
}
