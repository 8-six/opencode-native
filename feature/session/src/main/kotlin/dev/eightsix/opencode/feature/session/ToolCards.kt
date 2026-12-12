package dev.eightsix.opencode.feature.session

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.ToolContent
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import dev.eightsix.opencode.core.ui.OcIcon
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

private const val MAX_BODY = 6_000
private const val MAX_DIFF_LINES = 60

private enum class ToolKind { Bash, Read, Write, Edit, Search, Fetch, Task, Todo, Other }

private fun kindOf(name: String): ToolKind =
    when (name.lowercase()) {
        "bash", "shell" -> ToolKind.Bash
        "read", "list", "ls" -> ToolKind.Read
        "write" -> ToolKind.Write
        "edit", "patch", "apply_patch", "multiedit" -> ToolKind.Edit
        "grep", "glob", "codesearch", "websearch" -> ToolKind.Search
        "webfetch" -> ToolKind.Fetch
        "task", "agent" -> ToolKind.Task
        "todowrite", "todoread", "todo" -> ToolKind.Todo
        else -> ToolKind.Other
    }

private fun toolIcon(kind: ToolKind): Int =
    when (kind) {
        ToolKind.Bash -> OcIcons.Terminal
        ToolKind.Read -> OcIcons.Description
        ToolKind.Write, ToolKind.Edit -> OcIcons.Edit
        ToolKind.Search -> OcIcons.Search
        ToolKind.Fetch -> OcIcons.Language
        ToolKind.Task -> OcIcons.Hub
        ToolKind.Todo -> OcIcons.TaskAlt
        ToolKind.Other -> OcIcons.Build
    }

private fun JsonObject.str(vararg keys: String): String? = keys.firstNotNullOfOrNull { (this[it] as? JsonPrimitive)?.contentOrNull }

private fun inputOf(state: ToolState): JsonObject =
    when (state) {
        is ToolState.Running -> state.input
        is ToolState.Completed -> state.input
        is ToolState.Error -> state.input
        else -> JsonObject(emptyMap())
    }

private fun subtitleOf(
    kind: ToolKind,
    input: JsonObject,
): String? =
    when (kind) {
        ToolKind.Bash -> input.str("description", "command")
        ToolKind.Read, ToolKind.Write, ToolKind.Edit -> input.str("filePath", "path", "file")?.substringAfterLast('/')
        ToolKind.Search -> input.str("pattern", "query")
        ToolKind.Fetch -> input.str("url")
        ToolKind.Task -> input.str("description")
        ToolKind.Todo -> null
        ToolKind.Other -> input.values.firstNotNullOfOrNull { (it as? JsonPrimitive)?.contentOrNull }
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolCard(
    tool: ToolPart,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(tool.id) { mutableStateOf(false) }
    val state = tool.state
    val kind = kindOf(tool.name)
    val input = inputOf(state)
    val failed = state is ToolState.Error
    val live = state is ToolState.Streaming || state is ToolState.Running
    val output =
        when (state) {
            is ToolState.Completed -> state.content
            is ToolState.Error -> state.content
            else -> emptyList()
        }.filterIsInstance<ToolContent.Text>().joinToString("\n") { it.text }
    val hasBody = kind == ToolKind.Todo || output.isNotBlank() || input.isNotEmpty() || failed
    val container = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLow
    Surface(color = container, shape = RoundedCornerShape(20.dp), modifier = modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.clickable(enabled = hasBody) { open = !open }.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(32.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (live) {
                            LoadingIndicator(Modifier.size(24.dp))
                        } else {
                            OcIcon(toolIcon(kind), null, Modifier.size(18.dp))
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(tool.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    subtitleOf(kind, input)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (hasBody) {
                    OcIcon(if (open) OcIcons.ExpandMore else OcIcons.ChevronRight, null, Modifier.size(20.dp))
                }
            }
            if (open) {
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolBody(kind, input, output, state)
                }
            }
        }
    }
}

@Composable
private fun ToolBody(
    kind: ToolKind,
    input: JsonObject,
    output: String,
    state: ToolState,
) {
    when (kind) {
        ToolKind.Bash -> {
            input.str("command")?.let { Mono("$ $it", MaterialTheme.colorScheme.primary) }
            Mono(output)
        }

        ToolKind.Write -> {
            input.str("filePath", "path")?.let { Path(it) }
            input.str("content")?.let { DiffLines(it.lines().map { l -> "+$l" }) }
        }

        ToolKind.Edit -> {
            input.str("filePath", "path")?.let { Path(it) }
            val old = input.str("oldString", "old_string")
            val new = input.str("newString", "new_string")
            if (old != null && new != null) {
                DiffLines(old.lines().map { "-$it" } + new.lines().map { "+$it" })
            } else {
                Mono(output)
            }
        }

        ToolKind.Todo -> {
            Todos(input["todos"])
        }

        ToolKind.Read -> {
            input.str("filePath", "path")?.let { Path(it) }
            Mono(output)
        }

        else -> {
            if (input.isNotEmpty()) {
                Mono(
                    input.entries.joinToString("\n") { (k, v) -> "$k: " + ((v as? JsonPrimitive)?.contentOrNull ?: v.toString()) },
                )
            }
            Mono(output)
        }
    }
    (state as? ToolState.Error)?.error?.message?.takeIf { it.isNotBlank() }?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun Path(path: String) {
    Text(
        path.split('/').takeLast(3).joinToString("/", prefix = if (path.count { it == '/' } > 2) ".../" else ""),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.StartEllipsis,
    )
}

@Composable
private fun Mono(
    text: String,
    color: Color = Color.Unspecified,
) {
    if (text.isBlank()) return
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(12.dp)) {
        Text(
            text.take(MAX_BODY),
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(10.dp),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = color,
            softWrap = false,
        )
    }
}

@Composable
private fun DiffLines(lines: List<String>) {
    val add = Color(0xFF2E7D32).copy(alpha = 0.22f)
    val del = MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).width(IntrinsicSize.Max)) {
            lines.take(MAX_DIFF_LINES).forEach { line ->
                Text(
                    line,
                    Modifier.fillMaxWidth().background(if (line.startsWith("+")) add else del).padding(horizontal = 10.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun Todos(todos: JsonElement?) {
    val items = (todos as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
    items.forEach { t ->
        val status = t.str("status").orEmpty()
        val done = status == "completed"
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OcIcon(if (done) OcIcons.TaskAlt else OcIcons.Add, null, Modifier.size(18.dp))
            Text(
                t.str("content").orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                color = if (status == "in_progress") MaterialTheme.colorScheme.primary else Color.Unspecified,
            )
        }
    }
}
