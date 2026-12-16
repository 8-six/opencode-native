package dev.eightsix.opencode.feature.session

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.data.session.SessionGoal
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkChipsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun workChipsUseConsistentTonalContainerColors() {
        val scheme = darkColorScheme()
        assertEquals(scheme.secondaryContainer, workChipContainer(busy = true, scheme))
        assertEquals(scheme.onSecondaryContainer, workChipContent(busy = true, scheme))
        assertEquals(scheme.surfaceContainerHigh, workChipContainer(busy = false, scheme))
        assertEquals(scheme.onSurface, workChipContent(busy = false, scheme))
    }

    @Test
    fun goalAndBackgroundJobsRemainAvailableTogether() {
        var opened: WorkKind? = null
        compose.setContent {
            OpenCodeTheme {
                WorkChips(
                    jobs = listOf(JobRow("job", "shell", "running", "Build")),
                    todos = emptyList(),
                    goal = SessionGoal("Ship it", "active", null),
                    onOpen = { opened = it },
                )
            }
        }
        compose.onNodeWithText("1 command").assertIsDisplayed().performClick()
        assertEquals(WorkKind.Commands, opened)
        compose.onNodeWithText("Following goal").assertIsDisplayed().performClick()
        assertEquals(WorkKind.Goal, opened)
    }

    @Test
    fun `subagent job exposes its child session`() {
        val jobs =
            parseJobs(
                kotlinx.serialization.json.Json.parseToJsonElement(
                    """{"data":[{"id":"job_1","kind":"subagent","status":"running","title":"Objective","childSessionID":"ses_child","agent":"build","description":"Do things"}]}""",
                ),
            )
        assertEquals("ses_child", jobs.single().childSessionId)
        assertEquals("Objective", jobs.single().title)
    }

    @Test
    fun `goal sheet shows objective, reason, and real pause and clear actions`() {
        val commands = mutableListOf<String>()
        compose.setContent {
            OpenCodeTheme {
                WorkSheet(
                    kind = WorkKind.Goal,
                    jobs = emptyList(),
                    todos = emptyList(),
                    goal = SessionGoal("Ship the release", "active", "Because the audit is done"),
                    onCancel = {},
                    onGoalCommand = { commands += it },
                    onOpenSession = {},
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Ship the release").assertIsDisplayed()
        compose.onNodeWithText("Because the audit is done").assertIsDisplayed()
        compose.onNodeWithText("Pause").performClick()
        compose.onNodeWithText("Clear").performClick()
        assertEquals(listOf("pause", "clear"), commands)
    }

    @Test
    fun `goal sheet actions use expressive sizes and error tone`() {
        val scheme = darkColorScheme()
        var clearColors: ButtonColors? = null
        var pauseColors: ButtonColors? = null
        compose.setContent {
            OpenCodeTheme {
                clearColors = goalActionColors(true, scheme)
                pauseColors = goalActionColors(false, scheme)
                WorkSheet(
                    kind = WorkKind.Goal,
                    jobs = emptyList(),
                    todos = emptyList(),
                    goal = SessionGoal("Ship the release", "active", null),
                    onCancel = {},
                    onGoalCommand = {},
                    onOpenSession = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        val clear = requireNotNull(clearColors)
        val pause = requireNotNull(pauseColors)
        assertEquals(scheme.errorContainer, clear.containerColor)
        assertEquals(scheme.onErrorContainer, clear.contentColor)
        assertEquals(scheme.primary, pause.containerColor)
        assertEquals(scheme.onPrimary, pause.contentColor)
        val density = compose.density.density
        listOf("goal-pause", "goal-clear").forEach { tag ->
            val height =
                compose
                    .onNodeWithTag(tag)
                    .fetchSemanticsNode()
                    .size.height / density
            assertEquals("$tag height", 56f, height, 1f)
        }
    }

    @Test
    fun `subagent dismiss button is aligned with the row and cancels the job`() {
        var cancelled: String? = null
        compose.setContent {
            OpenCodeTheme {
                WorkSheet(
                    kind = WorkKind.Agents,
                    jobs = listOf(JobRow("job_1", "subagent", "running", "Explore", childSessionId = "ses_child")),
                    todos = emptyList(),
                    goal = null,
                    onCancel = { cancelled = it.id },
                    onGoalCommand = {},
                    onOpenSession = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        val title = compose.onNodeWithText("Explore").fetchSemanticsNode().boundsInRoot
        val dismiss =
            compose
                .onNodeWithContentDescription("Cancel Explore")
                .assertIsDisplayed()
                .fetchSemanticsNode()
                .boundsInRoot
        val density = compose.density.density
        assertEquals("dismiss centered on row", title.center.y, dismiss.center.y, 2f * density)
        compose.onNodeWithContentDescription("Cancel Explore").performClick()
        assertEquals("job_1", cancelled)
    }

    @Test
    fun `tapping a subagent row opens its child session`() {
        var opened: String? = null
        compose.setContent {
            OpenCodeTheme {
                WorkSheet(
                    kind = WorkKind.Agents,
                    jobs = listOf(JobRow("job_1", "subagent", "running", "Objective 03 gaps", childSessionId = "ses_child")),
                    todos = emptyList(),
                    goal = null,
                    onCancel = {},
                    onGoalCommand = {},
                    onOpenSession = { opened = it },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Objective 03 gaps").assertIsDisplayed().performClick()
        assertEquals("ses_child", opened)
    }
}
