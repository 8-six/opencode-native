package dev.eightsix.opencode.feature.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.network.PromptFileInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AttachmentStripTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun duplicateAttachmentsCanBeRemovedIndividually() {
        val image = PromptFileInput(uri = "data:image/png;base64,", name = "test.png")
        var attachments by mutableStateOf(listOf(image, image))
        compose.setContent {
            OpenCodeTheme {
                AttachmentStrip(attachments, onRemove = { index -> attachments = attachments.filterIndexed { i, _ -> i != index } })
            }
        }
        compose.onAllNodesWithContentDescription("Remove test.png")[1].performClick()
        assertEquals(listOf(image), attachments)
        compose.onNodeWithText("test.png").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Remove test.png")[0].performClick()
        assertEquals(emptyList<PromptFileInput>(), attachments)
    }
}
