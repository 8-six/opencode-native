package dev.eightsix.opencode.feature.session

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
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
        "task", "agent", "subagent" -> ToolKind.Task
        "todowrite", "todoread", "todo" -> ToolKind.Todo
        else -> ToolKind.Other
    }

private fun toolIcon(kind: ToolKind): Int =
    when (kind) {
        ToolKind.Bash -> OcIcons.Terminal
        ToolKind.Read -> OcIcons.Description
        ToolKind.Write -> OcIcons.NoteAdd
        ToolKind.Edit -> OcIcons.EditNote
        ToolKind.Search -> OcIcons.Search
        ToolKind.Fetch -> OcIcons.Language
        ToolKind.Task -> OcIcons.AccountTree
        ToolKind.Todo -> OcIcons.TaskAlt
        ToolKind.Other -> OcIcons.Build
    }

private fun JsonObject.str(vararg keys: String): String? = keys.firstNotNullOfOrNull { (this[it] as? JsonPrimitive)?.contentOrNull }

internal fun inputOf(state: ToolState): JsonObject =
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

@Composable
private fun titleOf(
    kind: ToolKind,
    name: String,
): String =
    when (kind) {
        ToolKind.Bash -> stringResource(R.string.tool_bash)
        ToolKind.Read -> stringResource(R.string.tool_read)
        ToolKind.Write -> stringResource(R.string.tool_write)
        ToolKind.Edit -> stringResource(R.string.tool_edit)
        ToolKind.Search -> stringResource(R.string.tool_search)
        ToolKind.Fetch -> stringResource(R.string.tool_fetch)
        ToolKind.Task -> stringResource(R.string.tool_task)
        ToolKind.Todo -> stringResource(R.string.tool_todo)
        ToolKind.Other -> name.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

/** How tool calls render: one slim line each, optionally folded into groups. Provided by the session screen from the preferences. */
data class ToolDisplay(
    val slim: Boolean = true,
    val group: Boolean = true,
    val thinking: dev.eightsix.opencode.core.model.ThinkingMode = dev.eightsix.opencode.core.model.ThinkingMode.Expanded,
)

val LocalToolDisplay = androidx.compose.runtime.compositionLocalOf { ToolDisplay() }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolCard(
    tool: ToolPart,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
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
    val clipboard = LocalClipboardManager.current
    val slim = LocalToolDisplay.current.slim
    // Slim rows sit inside the run's container; only failures and detailed cards paint their own background.
    val container =
        when {
            failed -> MaterialTheme.colorScheme.errorContainer
            slim -> androidx.compose.ui.graphics.Color.Transparent
            else -> MaterialTheme.colorScheme.surfaceContainer
        }
    val expandedText = stringResource(R.string.session_tool_expanded)
    val collapsedText = stringResource(R.string.session_tool_collapsed)
    val actionLabel = stringResource(if (open) R.string.session_collapse else R.string.session_expand)
    Surface(
        color = container,
        shape = if (slim) MaterialTheme.shapes.small else shape,
        modifier = modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column {
            Row(
                Modifier
                    .clickable(enabled = hasBody, role = Role.Button, onClickLabel = actionLabel) { open = !open }
                    .semantics(mergeDescendants = true) { if (hasBody) stateDescription = if (open) expandedText else collapsedText }
                    .padding(horizontal = 16.dp, vertical = if (slim) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (slim) 10.dp else 12.dp),
            ) {
                if (slim) {
                    val tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    if (live) {
                        LoadingIndicator(Modifier.size(24.dp))
                    } else {
                        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides tint) {
                            OcIcon(toolIcon(kind), null, Modifier.size(20.dp))
                        }
                    }
                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            titleOf(kind, tool.name),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        subtitleOf(kind, input)?.let {
                            Text(
                                it,
                                Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (live) LoadingIndicator(Modifier.size(32.dp)) else OcIcon(toolIcon(kind), null, Modifier.size(24.dp))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            titleOf(kind, tool.name),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        subtitleOf(kind, input)?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (hasBody) OcIcon(if (open) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(if (slim) 20.dp else 24.dp))
            }
            if (open) {
                SelectionContainer {
                    Column(
                        Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToolBody(kind, input, output, state)
                    }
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
            Mono(output, copyable = true)
        }

        ToolKind.Write -> {
            input.str("content")?.let { DiffLines(it.lines().map { l -> "+$l" }) }
        }

        ToolKind.Edit -> {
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
            Mono(output, copyable = true)
        }

        else -> {
            if (input.isNotEmpty()) {
                Mono(
                    input.entries.joinToString("\n") { (k, v) -> "$k: " + ((v as? JsonPrimitive)?.contentOrNull ?: v.toString()) },
                )
            }
            Mono(output, copyable = true)
        }
    }
    (state as? ToolState.Error)?.error?.message?.takeIf { it.isNotBlank() }?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun Mono(
    text: String,
    color: Color = Color.Unspecified,
    copyable: Boolean = false,
) {
    if (text.isBlank()) return
    val clipboard = LocalClipboardManager.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.small) {
        Column {
            Text(
                text.take(MAX_BODY),
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = color,
                softWrap = false,
            )
            if (copyable) {
                IconButton(onClick = { clipboard.setText(AnnotatedString(text)) }, Modifier.align(Alignment.End)) {
                    OcIcon(OcIcons.ContentCopy, stringResource(R.string.session_copy_output))
                }
            }
        }
    }
}

@Composable
private fun DiffLines(lines: List<String>) {
    val dark = isSystemInDarkTheme()
    val add = if (dark) Color(0xFF1E4D2B) else Color(0xFFC6EBCB)
    val del = MaterialTheme.colorScheme.errorContainer
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.small) {
        BoxWithConstraints {
            val full = maxWidth
            Column(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = full).width(IntrinsicSize.Max)) {
                lines.take(MAX_DIFF_LINES).forEach { line ->
                    Text(
                        line,
                        Modifier
                            .fillMaxWidth()
                            .background(if (line.startsWith("+")) add else del)
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        softWrap = false,
                    )
                }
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
