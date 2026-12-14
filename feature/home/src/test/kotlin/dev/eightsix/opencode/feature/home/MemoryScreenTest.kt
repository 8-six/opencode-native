package dev.eightsix.opencode.feature.home

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.MemoryItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MemoryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun string(
        id: Int,
        vararg args: Any,
    ) = RuntimeEnvironment.getApplication().getString(id, *args)

    private fun show(
        state: MemoryState,
        onPin: (MemoryItem, Boolean) -> Unit = { _, _ -> },
        onQuery: (String) -> Unit = {},
        onTag: (String?) -> Unit = {},
    ) {
        compose.setContent {
            OpenCodeTheme {
                MemoryContent(
                    state = state,
                    onBack = {},
                    onTab = {},
                    onRefresh = {},
                    onQuery = onQuery,
                    onSearch = {},
                    onTag = onTag,
                    onLoadMore = {},
                    onAddMemory = { _, _, _, _, _ -> },
                    onUpdateMemory = { _, _, _, _ -> },
                    onDeleteMemory = {},
                    onPin = onPin,
                    onSaveSkill = { _, _, _, _, _, _, _, _ -> },
                    onDeleteSkill = {},
                    onSaveConnection = { _, _, _ -> },
                    onForgetSecret = {},
                )
            }
        }
    }

    @Test
    fun memoryCardShowsDetailsAndPins() {
        val item =
            MemoryItem(
                id = "m1",
                content = "Prefers Kotlin over Java",
                memoryType = "preference",
                displayName = "Language",
                tags = listOf("kotlin"),
                createdAt = "2026-12-14T10:00:00Z",
                isPinned = false,
            )
        var pinned: Pair<MemoryItem, Boolean>? = null
        show(
            MemoryState(
                tab = MemoryTab.Memories,
                loading = false,
                connected = true,
                memories = listOf(item),
                total = 1,
            ),
            onPin = { memory, value -> pinned = memory to value },
        )
        compose.onNodeWithText("Prefers Kotlin over Java").assertExists()
        compose.onNodeWithText("Language").assertExists()
        compose.onNodeWithContentDescription(string(R.string.memory_actions)).performClick()
        compose.onNodeWithText(string(R.string.memory_pin)).performClick()
        assertEquals(item, pinned?.first)
        assertEquals(true, pinned?.second)
    }

    @Test
    fun noMatchesOffersClearFilters() {
        var query: String? = "unset"
        var tag: String? = "unset"
        show(
            MemoryState(
                tab = MemoryTab.Memories,
                loading = false,
                connected = true,
                query = "zzz",
            ),
            onQuery = { query = it },
            onTag = { tag = it },
        )
        compose.onNodeWithText(string(R.string.memory_no_match)).assertExists()
        compose.onNodeWithText(string(R.string.memory_clear_filters)).performClick()
        assertEquals("", query)
        assertEquals(null, tag)
    }
}
