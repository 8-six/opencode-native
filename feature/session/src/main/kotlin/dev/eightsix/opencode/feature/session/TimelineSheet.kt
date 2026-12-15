package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.UserMessage
import dev.eightsix.opencode.core.ui.groupedShape
import dev.eightsix.opencode.core.ui.relativeTime

/** One turn: what the user asked and the first line of the agent's answer. [messageIndex] indexes the oldest-first list. */
data class Turn(
    val messageIndex: Int,
    val question: String,
    val answer: String?,
    val time: Long? = null,
)

/** The timeline is compact: the most recent three turns only. */
internal fun recentTurns(turns: List<Turn>): List<Turn> = turns.takeLast(TIMELINE_MAX)

private const val TIMELINE_MAX = 3

internal fun turnsOf(messages: List<Message>): List<Turn> =
    messages.mapIndexedNotNull { i, m ->
        if (m !is UserMessage) return@mapIndexedNotNull null
        val reply =
            (messages.getOrNull(i + 1) as? AssistantMessage)
                ?.content
                ?.filterIsInstance<TextPart>()
                ?.firstOrNull { it.text.isNotBlank() }
                ?.text
        Turn(
            i,
            m.text
                .trim()
                .lineSequence()
                .firstOrNull()
                .orEmpty(),
            reply?.trim()?.lineSequence()?.firstOrNull(),
            m.time.created.takeIf { it > 0 },
        )
    }

/** The timeline section of the session drawer: user messages with the first line of each answer; a tap scrolls the transcript there. */
internal fun androidx.compose.foundation.lazy.LazyListScope.timelineItems(
    turns: List<Turn>,
    onPick: (Turn) -> Unit,
) {
    val shown = recentTurns(turns)
    if (shown.isEmpty()) {
        item(key = "tl-empty") { Text(stringResource(R.string.timeline_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    items(shown.size, key = { "tl" + shown[it].messageIndex }) { i ->
        val t = shown[i]
        Surface(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(t) },
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = groupedShape(i, shown.size),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        t.question.ifBlank { "…" },
                        Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    t.time?.let {
                        Text(
                            relativeTime(it),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                t.answer?.let {
                    Text(
                        it,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
