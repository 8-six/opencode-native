package dev.eightsix.opencode.feature.session

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.AgentSwitchedMessage
import dev.eightsix.opencode.core.model.AssistantContent
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.CompactionMessage
import dev.eightsix.opencode.core.model.IdleMessage
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.ReasoningPart
import dev.eightsix.opencode.core.model.ShellMessage
import dev.eightsix.opencode.core.model.SkillMessage
import dev.eightsix.opencode.core.model.SyntheticMessage
import dev.eightsix.opencode.core.model.SystemMessage
import dev.eightsix.opencode.core.model.TextPart
import dev.eightsix.opencode.core.model.ThinkingMode
import dev.eightsix.opencode.core.model.ToolContent
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import dev.eightsix.opencode.core.model.UserMessage
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcMarkdown
import dev.eightsix.opencode.core.ui.groupedShape

@Composable
fun MessageItem(
    message: Message,
    onRevert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (message) {
        is UserMessage -> {
            UserBubble(message.text, { onRevert(message.id) }, modifier)
        }

        is AssistantMessage -> {
            AssistantBlock(message, modifier)
        }

        is SyntheticMessage -> {
            Note(message.description ?: message.text, modifier)
        }

        is SystemMessage -> {
            Note(message.description ?: message.text, modifier)
        }

        is SkillMessage -> {
            Note(message.name, modifier)
        }

        is ShellMessage -> {
            Note("$ " + message.command, modifier, mono = true)
        }

        is CompactionMessage -> {
            Note(stringResource(R.string.session_compaction), modifier)
        }

        is AgentSwitchedMessage -> {
            Note(stringResource(R.string.session_agent_switched, message.agent), modifier)
        }

        is IdleMessage -> {
            when (message.outcome) {
                "failed" -> Note(message.error?.message ?: stringResource(R.string.session_idle_failed), modifier, error = true)
                "interrupted" -> Note(stringResource(R.string.session_idle_interrupted), modifier)
                else -> Unit
            }
        }

        else -> {
            Unit
        }
    }
}

@Composable
private fun UserBubble(
    text: String,
    onRevert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.large.copy(bottomEnd = CornerSize(4.dp)),
            modifier = Modifier.combinedClickable(onClick = {}, onLongClick = { menu = true }),
        ) {
            Text(text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.message_revert)) },
                onClick = {
                    menu = false
                    onRevert()
                },
            )
        }
    }
}

@Composable
private fun Note(
    text: String,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
    error: Boolean = false,
) {
    Text(
        text,
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        fontFamily = if (mono) FontFamily.Monospace else null,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun AssistantBlock(
    message: AssistantMessage,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val display = LocalToolDisplay.current
        val folded = display.thinking == ThinkingMode.Grouped
        val visible =
            message.content.filter {
                when (it) {
                    is TextPart -> it.text.isNotBlank()
                    is ReasoningPart -> it.text.isNotBlank()
                    is ToolPart -> true
                    else -> false
                }
            }
        var index = 0
        while (index < visible.size) {
            val part = visible[index]
            when {
                part is TextPart -> {
                    OcMarkdown(part.text)
                    index++
                }

                part is ReasoningPart && !folded -> {
                    Thinking(part, open = display.thinking == ThinkingMode.Expanded, key = message.id + ":" + index)
                    index++
                }

                else -> {
                    // Tool calls, plus reasoning when it is grouped with them, form one run.
                    val run = visible.drop(index).takeWhile { it is ToolPart || (folded && it is ReasoningPart) }
                    ToolRun(run, message.id + ":" + index)
                    index += run.size
                }
            }
        }
        message.error?.let { Note(it.message, error = true) }
    }
}

/** Reasoning shown by itself: a quiet header with the text below. Open by default (Settings > Conversation). */
@Composable
private fun Thinking(
    part: ReasoningPart,
    open: Boolean,
    key: String,
) {
    var shown by rememberSaveable(key) { mutableStateOf(open) }
    val running = part.time?.completed == null
    val stateText = stringResource(if (shown) R.string.session_tool_expanded else R.string.session_tool_collapsed)
    val actionLabel = stringResource(if (shown) R.string.session_collapse else R.string.session_expand)
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier
                .clickable(role = Role.Button, onClickLabel = actionLabel) { shown = !shown }
                .semantics(mergeDescendants = true) { stateDescription = stateText }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (running) LoadingIndicator(Modifier.size(24.dp)) else OcIcon(OcIcons.Psychology, null, Modifier.size(20.dp))
            Text(
                stringResource(if (running) R.string.session_thinking else R.string.session_thought),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OcIcon(if (shown) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(20.dp))
        }
        if (shown) Text(part.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A reasoning row inside a tool run (only when Settings groups thinking with the tools). */
@Composable
private fun ThinkingRow(
    part: ReasoningPart,
    key: String,
) {
    var shown by rememberSaveable(key) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier.clickable(role = Role.Button) { shown = !shown }.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OcIcon(OcIcons.Psychology, null, Modifier.size(20.dp))
            Text(stringResource(R.string.session_thought), style = MaterialTheme.typography.bodyMedium)
            Text(
                part.text
                    .trim()
                    .lineSequence()
                    .firstOrNull()
                    .orEmpty(),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            OcIcon(if (shown) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(20.dp))
        }
        if (shown) {
            Text(
                part.text,
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A run of consecutive tool calls. Slim mode (default): one container of rows, folded behind a plain "Used N tools" line when
 * grouping is on. Detailed mode: one card per call.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolRun(
    run: List<AssistantContent>,
    key: String,
) {
    val display = LocalToolDisplay.current
    var open by rememberSaveable(key) { mutableStateOf(false) }
    val folded = display.group && run.size >= 2
    val rows: @Composable () -> Unit = {
        run.forEachIndexed { i, item ->
            when (item) {
                is ToolPart -> {
                    ToolCard(item, shape = groupedShape(i, run.size))
                }

                is ReasoningPart -> {
                    ThinkingRow(item, key + ":" + i)
                }

                else -> {
                    Unit
                }
            }
        }
    }
    Column {
        if (!display.slim) {
            if (!folded || open) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { rows() }
            }
        } else if (!folded || open) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(vertical = 4.dp)) { rows() }
            }
        }
        if (folded) {
            val stateText = stringResource(if (open) R.string.session_tool_expanded else R.string.session_tool_collapsed)
            val actionLabel = stringResource(if (open) R.string.session_collapse else R.string.session_expand)
            val live = run.any { it is ToolPart && (it.state is ToolState.Streaming || it.state is ToolState.Running) }
            val failed = run.any { it is ToolPart && it.state is ToolState.Error }
            Row(
                Modifier
                    .clickable(role = Role.Button, onClickLabel = actionLabel) { open = !open }
                    .semantics(mergeDescendants = true) { stateDescription = stateText }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (live) LoadingIndicator(Modifier.size(24.dp))
                Text(
                    pluralStringResource(R.plurals.tools_used, run.size, run.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OcIcon(if (open) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(20.dp))
            }
        }
    }
}
