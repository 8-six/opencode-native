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
        val visible =
            message.content.filter {
                when (it) {
                    is TextPart -> it.text.isNotBlank()
                    is ReasoningPart -> it.text.isNotBlank()
                    is ToolPart -> true
                    else -> false
                }
            }
        val grouping = LocalToolDisplay.current.group
        var index = 0
        while (index < visible.size) {
            val part = visible[index]
            if (part is TextPart) {
                OcMarkdown(part.text)
                index++
                continue
            }
            // Reasoning and tool calls in a row connect like a button group.
            val segment = visible.drop(index).takeWhile { it !is TextPart }
            val total = segment.sumOf { p -> if (p is ReasoningPart) 1 else 0 } + toolEntries(segment, grouping)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var at = 0
                var i = 0
                while (i < segment.size) {
                    val p = segment[i]
                    if (p is ReasoningPart) {
                        Reasoning(p, groupedShape(at, total))
                        at++
                        i++
                    } else {
                        val run = segment.drop(i).takeWhile { it is ToolPart }.filterIsInstance<ToolPart>()
                        ToolRun(run, at, total)
                        at += if (grouping && run.size >= 2) 1 else run.size
                        i += run.size
                    }
                }
            }
            index += segment.size
        }
        message.error?.let { Note(it.message, error = true) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Reasoning(
    part: ReasoningPart,
    shape: Shape,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val running = part.time?.completed == null
    val stateText = stringResource(if (open) R.string.session_tool_expanded else R.string.session_tool_collapsed)
    val actionLabel = stringResource(if (open) R.string.session_collapse else R.string.session_expand)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = shape, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .clickable(role = Role.Button, onClickLabel = actionLabel) { open = !open }
                .semantics { stateDescription = stateText }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (running) {
                    LoadingIndicator(Modifier.size(24.dp))
                } else {
                    OcIcon(OcIcons.Psychology, null, Modifier.size(20.dp))
                }
                Text(
                    stringResource(if (running) R.string.session_thinking else R.string.session_thought),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OcIcon(if (open) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(20.dp))
            }
            AnimatedVisibility(open) {
                Text(part.text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** A run of consecutive tool calls. With grouping on, two or more fold into one expandable summary row. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolRun(
    run: List<ToolPart>,
    start: Int,
    total: Int,
) {
    val display = LocalToolDisplay.current
    val live = run.any { it.state is ToolState.Streaming || it.state is ToolState.Running }
    val failed = run.any { it.state is ToolState.Error }
    var open by rememberSaveable(run.first().id) { mutableStateOf(false) }
    if (!display.group || run.size < 2) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            run.forEachIndexed { i, tool -> ToolCard(tool, shape = groupedShape(start + i, total)) }
        }
        return
    }
    val shown = open
    val stateText = stringResource(if (shown) R.string.session_tool_expanded else R.string.session_tool_collapsed)
    val actionLabel = stringResource(if (shown) R.string.session_collapse else R.string.session_expand)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = groupedShape(start, total), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize()) {
            Row(
                Modifier
                    .clickable(role = Role.Button, onClickLabel = actionLabel) { open = !open }
                    .semantics(mergeDescendants = true) { stateDescription = stateText }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (live) LoadingIndicator(Modifier.size(24.dp)) else OcIcon(OcIcons.Build, null, Modifier.size(20.dp))
                Text(
                    pluralStringResource(R.plurals.tools_group, run.size, run.size),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                OcIcon(if (shown) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(20.dp))
            }
            if (shown) {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                    run.forEach { ToolCard(it, shape = MaterialTheme.shapes.small) }
                }
            }
        }
    }
}

private fun toolEntries(
    segment: List<Any>,
    grouping: Boolean,
): Int {
    var n = 0
    var i = 0
    while (i < segment.size) {
        if (segment[i] is ToolPart) {
            var len = 0
            while (i + len < segment.size && segment[i + len] is ToolPart) len++
            n += if (grouping && len >= 2) 1 else len
            i += len
        } else {
            i++
        }
    }
    return n
}
