package dev.eightsix.opencode.feature.home

import android.graphics.Insets
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.Project
import dev.eightsix.opencode.core.ui.ocMonoFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.core.graphics.Insets as CoreInsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProjectPickerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun folderRowsShowMonoMiddleEllipsizedPathsAndPick() {
        var picked: String? = null
        val longPath = "/home/user/Projects/a-very-long-parent-directory/another/deep/folder/project"
        compose.setContent {
            OpenCodeTheme {
                ProjectPickerContent(
                    mode = ProjectPick.Files,
                    projects =
                        listOf(
                            Project(id = "p1", canonical = "/home/user/work"),
                            Project(id = "p2", canonical = longPath),
                        ),
                    onPick = { picked = it.id },
                    onOtherFolder = {},
                )
            }
        }
        compose.onNodeWithText("work").performClick()
        assertEquals("p1", picked)
        val pathNode =
            compose.onNodeWithText(longPath, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        pathNode.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertTrue("long path has a text layout", results.isNotEmpty())
        val layout = results.first()
        assertEquals(1, layout.layoutInput.maxLines)
        assertEquals(TextOverflow.MiddleEllipsis, layout.layoutInput.overflow)
        assertEquals(ocMonoFamily(), layout.layoutInput.style.fontFamily)
    }

    @Test
    fun otherFolderActionIsAvailableForNewSessions() {
        var other = 0
        compose.setContent {
            OpenCodeTheme {
                ProjectPickerContent(
                    mode = ProjectPick.NewSession,
                    projects = listOf(Project(id = "p1", canonical = "/home/user/work")),
                    onPick = {},
                    onOtherFolder = { other++ },
                )
            }
        }
        compose.onNodeWithText("New project folder").performClick()
        assertEquals(1, other)
    }

    @Test
    fun lastFolderRowStaysAboveTheNavigationBarInset() {
        val projects = (0 until 30).map { Project(id = "p$it", canonical = "/home/user/folder-$it") }
        var rootView: android.view.View? = null
        compose.setContent {
            OpenCodeTheme {
                rootView = LocalView.current
                ProjectPickerContent(
                    mode = ProjectPick.Files,
                    projects = projects,
                    onPick = {},
                    onOtherFolder = {},
                )
            }
        }
        compose.waitForIdle()
        val density = compose.density.density
        val navPx = (40 * density).toInt()
        compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(
                rootView!!,
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), CoreInsets.of(0, 0, 0, navPx))
                    .build(),
            )
        }
        compose.waitForIdle()
        compose.onNodeWithTag("project-picker-list").performScrollToNode(hasText("folder-29"))
        compose.waitForIdle()
        val rootBottom =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .boundsInRoot.bottom
        val lastBottom =
            compose
                .onNodeWithText("folder-29")
                .fetchSemanticsNode()
                .boundsInRoot.bottom
        assertTrue(
            "last row bottom $lastBottom must be above ${rootBottom - navPx}",
            lastBottom <= rootBottom - navPx + 1f,
        )
    }
}
