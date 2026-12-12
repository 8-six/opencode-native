package dev.eightsix.opencode.feature.session

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.res.stringResource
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
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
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
        message.content.forEach { part ->
            when (part) {
                is TextPart -> if (part.text.isNotBlank()) OcMarkdown(part.text)
                is ReasoningPart -> if (part.text.isNotBlank()) Reasoning(part)
                is ToolPart -> ToolRow(part)
                else -> Unit
            }
        }
        message.error?.let { Note(it.message, error = true) }
    }
}

@Composable
private fun Reasoning(part: ReasoningPart) {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.clickable { open = !open }.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OcIcon(OcIcons.Psychology, null, Modifier.size(18.dp))
                Text(stringResource(R.string.session_thinking), style = MaterialTheme.typography.labelLarge)
                if (part.time?.completed == null) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            }
            AnimatedVisibility(open) {
                Text(part.text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ToolRow(tool: ToolPart) {
    var open by rememberSaveable(tool.id) { mutableStateOf(false) }
    val state = tool.state
    val (icon, label) =
        when (state) {
            is ToolState.Completed -> OcIcons.TaskAlt to stringResource(R.string.session_tool_done)
            is ToolState.Error -> OcIcons.Error to stringResource(R.string.session_tool_failed)
            else -> OcIcons.Build to stringResource(R.string.session_tool_running)
        }
    val output =
        when (state) {
            is ToolState.Completed -> state.content
            is ToolState.Error -> state.content
            else -> emptyList()
        }.filterIsInstance<ToolContent.Text>().joinToString("\n") { it.text }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.clickable { open = !open }.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OcIcon(icon, label, Modifier.size(18.dp))
                Text(tool.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                if (state is ToolState.Streaming ||
                    state is ToolState.Running
                ) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                }
            }
            AnimatedVisibility(open && output.isNotBlank()) {
                Text(
                    output.take(MAX_TOOL_OUTPUT),
                    Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

private const val MAX_TOOL_OUTPUT = 4_000
