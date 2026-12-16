package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.FsEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.core.graphics.Insets as CoreInsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FilesInsetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `last tree row stays above the navigation bar inset`() {
        val entries = (0 until 40).map { FsEntry(path = "file-$it.txt", type = "file") }
        val state = FilesState(directory = "/work", children = mapOf(ROOT to entries))
        val listState = LazyListState()
        var rootView: android.view.View? = null
        compose.setContent {
            OpenCodeTheme {
                rootView = LocalView.current
                CompositionLocalProvider(
                    LocalTranscriptList provides
                        androidx.compose.foundation.lazy
                            .rememberLazyListState(),
                ) {
                    TreePane(
                        state = state,
                        actions = TreeActions({}, {}, {}, {}, {}),
                        ui = TreeUi(listState),
                        onBack = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        val density = compose.density.density
        val navPx = (40 * density).toInt()
        val view = rootView!!
        compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(
                view,
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), CoreInsets.of(0, 0, 0, navPx))
                    .build(),
            )
        }
        compose.waitForIdle()
        CoroutineScope(Dispatchers.Main).launch { listState.scrollToItem(entries.lastIndex) }
        compose.waitForIdle()
        compose.waitUntil(5_000) { listState.firstVisibleItemIndex >= 30 }
        val rootBottom =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .boundsInRoot.bottom
        val lastBottom =
            compose
                .onNodeWithText("file-39.txt")
                .fetchSemanticsNode()
                .boundsInRoot.bottom
        assertTrue("last row bottom $lastBottom must be above inset ${rootBottom - navPx}", lastBottom <= rootBottom - navPx + 1f)
    }
}
