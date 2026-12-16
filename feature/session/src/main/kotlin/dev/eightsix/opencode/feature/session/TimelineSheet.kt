package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.UserMessage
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

/** The timeline rows inside the session drawer's Timeline accordion. */
@Composable
internal fun TimelineContent(
    turns: List<Turn>,
    onPick: (Turn) -> Unit,
) {
    val shown = recentTurns(turns)
    if (shown.isEmpty()) {
        Text(
            stringResource(R.string.timeline_empty),
            Modifier.padding(horizontal = OcDimens.sizes.rowPadH, vertical = 10.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(Modifier.fillMaxWidth()) {
            shown.forEach { turn -> TimelineTurnRow(turn) { onPick(turn) } }
        }
    }
}

@Composable
private fun TimelineTurnRow(
    turn: Turn,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = OcDimens.sizes.rowMin)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = OcDimens.sizes.rowPadH, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                turn.question.ifBlank { "…" },
                Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            turn.time?.let {
                Text(
                    relativeTime(it),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        turn.answer?.let {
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
