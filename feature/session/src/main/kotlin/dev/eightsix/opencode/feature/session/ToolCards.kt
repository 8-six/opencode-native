package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.ToolContent
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.model.ToolState
import dev.eightsix.opencode.core.ui.DarkSyntax
import dev.eightsix.opencode.core.ui.Lang
import dev.eightsix.opencode.core.ui.LightSyntax
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.Syntax
import dev.eightsix.opencode.core.ui.highlight
import dev.eightsix.opencode.core.ui.rememberHighlighted
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

private const val MAX_LINES = 200
private const val MAX_DIFF_LINES = 120
private val MAX_BODY_HEIGHT = 280.dp

private enum class ToolKind { Bash, Read, Write, Edit, Search, Fetch, Task, Todo, Code, Other }

private fun kindOf(name: String): ToolKind =
    when (name.substringAfterLast('.').lowercase()) {
        "execute" -> ToolKind.Code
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
        ToolKind.Read -> OcIcons.Article
        ToolKind.Write -> OcIcons.EditDocument
        ToolKind.Edit -> OcIcons.Edit
        ToolKind.Search -> OcIcons.ManageSearch
        ToolKind.Fetch -> OcIcons.CloudDownload
        ToolKind.Task -> OcIcons.SmartToy
        ToolKind.Todo -> OcIcons.Checklist
        ToolKind.Code -> OcIcons.DataObject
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
        ToolKind.Bash -> {
            input.str("description", "command")
        }

        ToolKind.Read, ToolKind.Write, ToolKind.Edit -> {
            input.str("filePath", "path", "file")?.substringAfterLast('/')
        }

        ToolKind.Search -> {
            input.str("pattern", "query")
        }

        ToolKind.Fetch -> {
            input.str("url")
        }

        ToolKind.Task -> {
            input.str("description")
        }

        ToolKind.Todo -> {
            null
        }

        ToolKind.Code -> {
            input
                .str("code")
                ?.lineSequence()
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
        }

        ToolKind.Other -> {
            input.values.firstNotNullOfOrNull { (it as? JsonPrimitive)?.contentOrNull }
        }
    }

/** The tool's own name, one word: "bash", "webfetch" and "mcp_server_tool" show as "Bash", "Webfetch", "Tool". */
private fun titleOf(name: String): String =
    name
        .substringAfterLast('.')
        .substringAfterLast('_')
        .ifEmpty { name }
        .replaceFirstChar { it.uppercase() }

/** How tool calls render: one slim line each, optionally folded into groups. Provided by the session screen from the preferences. */
data class ToolDisplay(
    val slim: Boolean = true,
    val group: Boolean = true,
    val thinking: dev.eightsix.opencode.core.model.ThinkingMode = dev.eightsix.opencode.core.model.ThinkingMode.Expanded,
)

val LocalToolDisplay = androidx.compose.runtime.compositionLocalOf { ToolDisplay() }

/** Records where a header sits on screen. */
internal fun Modifier.trackY(state: androidx.compose.runtime.MutableFloatState): Modifier =
    onGloballyPositioned { state.floatValue = it.positionInRoot().y }

/**
 * Toggles a fold and keeps its header where it was. The transcript is a reversed list, so a row that grows would
 * otherwise push its header up the screen instead of opening downwards.
 */
internal fun toggleAnchored(
    list: androidx.compose.foundation.lazy.LazyListState?,
    scope: kotlinx.coroutines.CoroutineScope,
    headerY: androidx.compose.runtime.MutableFloatState,
    toggle: () -> Unit,
) {
    val before = headerY.floatValue
    toggle()
    if (list == null) return
    scope.launch {
        withFrameNanos { }
        withFrameNanos { }
        val drift = headerY.floatValue - before
        if (drift != 0f) list.scrollBy(-drift)
    }
}

/** The transcript list, so a tool that closes can keep its header where it was. */
val LocalTranscriptList = androidx.compose.runtime.compositionLocalOf<androidx.compose.foundation.lazy.LazyListState?> { null }

private fun textOf(content: List<ToolContent>): String = content.filterIsInstance<ToolContent.Text>().joinToString("\n") { it.text }

/** A shell result is JSON like {"output": "..."}; show just the output. */
private fun readable(text: String): String {
    val obj =
        runCatching {
            kotlinx.serialization.json.Json
                .parseToJsonElement(text) as? JsonObject
        }.getOrNull() ?: return text
    return obj.str("output") ?: text
}

/**
 * Code Mode runs every tool through one "execute" call; its metadata lists the calls it made. Show each call as its own tool
 * (Edit, Write, Ran command...), plus a "Ran code" row when there is not exactly one call.
 */
internal fun splitExecute(tool: ToolPart): List<ToolPart> {
    if (kindOf(tool.name) != ToolKind.Code) return listOf(tool)
    val state = tool.state
    val metadata =
        when (state) {
            is ToolState.Completed -> state.metadata
            is ToolState.Error -> state.metadata
            is ToolState.Running -> state.metadata
            else -> null
        }
    val calls = (metadata?.get("toolCalls") as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
    val outer =
        when (state) {
            is ToolState.Completed -> textOf(state.content)
            is ToolState.Error -> textOf(state.content)
            else -> ""
        }
    val inner =
        calls.mapIndexed { i, call ->
            val input = call["input"] as? JsonObject ?: JsonObject(emptyMap())
            val status = call.str("status").orEmpty()
            val single = calls.size == 1
            val callState: ToolState =
                when {
                    status == "error" || status == "failed" || (single && state is ToolState.Error) -> {
                        ToolState
                            .Error(
                                input,
                                (state as? ToolState.Error)?.error ?: dev.eightsix.opencode.core.model
                                    .StructuredError(message = status),
                            )
                    }

                    status == "running" || (state is ToolState.Running && i == calls.lastIndex && status != "completed") -> {
                        ToolState.Running(input)
                    }

                    else -> {
                        ToolState
                            .Completed(input, if (single && outer.isNotBlank()) listOf(ToolContent.Text(readable(outer))) else emptyList())
                    }
                }
            ToolPart(id = tool.id + "#" + i, name = call.str("tool").orEmpty(), state = callState)
        }
    return if (calls.size == 1) inner else inner + tool.copy(id = tool.id + "#code")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolCard(
    tool: ToolPart,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
) {
    var open by rememberSaveable(tool.id) { mutableStateOf(false) }
    val list = LocalTranscriptList.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val headerY = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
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
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                Modifier
                    .trackY(headerY)
                    .clickable(enabled = hasBody, role = Role.Button, onClickLabel = actionLabel) {
                        toggleAnchored(list, scope, headerY) { open = !open }
                    }.semantics(mergeDescendants = true) { if (hasBody) stateDescription = if (open) expandedText else collapsedText }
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
                            titleOf(tool.name),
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
                            titleOf(tool.name),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        subtitleOf(kind, input)?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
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
    val fileLang = Syntax.language(input.str("filePath", "path", "file"))
    when (kind) {
        ToolKind.Bash -> {
            input.str("command")?.let { Mono("$ $it", MaterialTheme.colorScheme.primary) }
            Mono(output)
        }

        ToolKind.Write -> {
            input.str("content")?.let { DiffLines(it.lines().map { l -> "+$l" }, fileLang) }
        }

        ToolKind.Edit -> {
            val old = input.str("oldString", "old_string")
            val new = input.str("newString", "new_string")
            if (old != null && new != null) {
                DiffLines(old.lines().map { "-$it" } + new.lines().map { "+$it" }, fileLang)
            } else {
                Mono(output)
            }
        }

        ToolKind.Todo -> {
            Todos(input["todos"])
        }

        ToolKind.Read -> {
            Mono(output, lang = fileLang)
        }

        ToolKind.Code -> {
            input.str("code")?.let { Mono(it, lang = Syntax.language("ts")) }
            Mono(readable(output))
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
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun Mono(
    text: String,
    color: Color = Color.Unspecified,
    lang: Lang? = null,
) {
    if (text.isBlank()) return
    val lines = text.lines()
    val shown =
        if (lines.size >
            MAX_LINES
        ) {
            lines.take(MAX_LINES).joinToString("\n") + "\n… +" + (lines.size - MAX_LINES) + " lines"
        } else {
            text
        }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.small) {
        Text(
            rememberHighlighted(shown, lang),
            Modifier
                .fillMaxWidth()
                .heightIn(max = MAX_BODY_HEIGHT)
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = color,
            softWrap = false,
        )
    }
}

@Composable
private fun DiffLines(
    lines: List<String>,
    lang: Lang? = null,
) {
    val dark = isSystemInDarkTheme()
    val add = if (dark) Color(0xFF1E4D2B) else Color(0xFFC6EBCB)
    val del = MaterialTheme.colorScheme.errorContainer
    val colors = if (dark) DarkSyntax else LightSyntax
    val shownLines =
        remember(lines, lang, dark) {
            lines.take(MAX_DIFF_LINES).map { line ->
                androidx.compose.ui.text.buildAnnotatedString {
                    append(line.take(1))
                    append(" ")
                    append(highlight(line.drop(1), lang, colors))
                }
            }
        }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.small) {
        BoxWithConstraints {
            val full = maxWidth
            Column(
                Modifier
                    .heightIn(max = MAX_BODY_HEIGHT)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .widthIn(min = full)
                    .width(IntrinsicSize.Max),
            ) {
                shownLines.forEachIndexed { i, line ->
                    Text(
                        line,
                        Modifier
                            .fillMaxWidth()
                            .background(if (lines[i].startsWith("+")) add else del)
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
