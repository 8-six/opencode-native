package dev.eightsix.opencode.feature.session

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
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
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcCodeBlock
import dev.eightsix.opencode.core.ui.OcCollapsible
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.Syntax
import dev.eightsix.opencode.core.ui.highlightDiff
import dev.eightsix.opencode.core.ui.isDarkSyntaxTheme
import dev.eightsix.opencode.core.ui.rememberHighlighted
import dev.eightsix.opencode.core.ui.splitRecommended
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

private const val MAX_LINES = 200
private const val MAX_DIFF_LINES = 120
private const val READ_PREVIEW_LINES = 40
private const val MAX_IMAGE_DIM = 1600
private val MAX_BODY_HEIGHT = 280.dp
private const val MAX_MARKDOWN = 20_000

private enum class ToolKind { Bash, Read, Write, Edit, Search, Fetch, Task, Todo, Code, Question, Other }

private fun kindOf(name: String): ToolKind =
    when (name.substringAfterLast('.').lowercase()) {
        "execute" -> ToolKind.Code
        "bash", "shell" -> ToolKind.Bash
        "read", "list", "ls" -> ToolKind.Read
        "write" -> ToolKind.Write
        "edit", "patch", "apply_patch", "multiedit" -> ToolKind.Edit
        "grep", "glob", "codesearch", "websearch", "search" -> ToolKind.Search
        "webfetch" -> ToolKind.Fetch
        "task", "agent", "subagent" -> ToolKind.Task
        "todowrite", "todoread", "todo" -> ToolKind.Todo
        "question", "ask" -> ToolKind.Question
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
        ToolKind.Question -> OcIcons.Help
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
            input.str("filePath", "path", "file")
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

        ToolKind.Todo, ToolKind.Question -> {
            null
        }

        ToolKind.Code -> {
            input
                .str("code")
                ?.lineSequence()
                ?.map { it.trim() }
                ?.firstOrNull { it.isNotEmpty() && !isTrivialCodeLine(it) }
        }

        ToolKind.Other -> {
            input.values.firstNotNullOfOrNull { (it as? JsonPrimitive)?.contentOrNull }
        }
    }

private fun subtitleOf(
    name: String,
    kind: ToolKind,
    input: JsonObject,
): String? = if (opencodeTool(name) != null) opencodeSubtitle(name, input) else subtitleOf(kind, input)

private val FILE_KINDS = setOf(ToolKind.Read, ToolKind.Write, ToolKind.Edit)

/** Monospace only for code: a shell command (no description), a grep/glob pattern, and Code Mode source. */
private fun subtitleIsCode(
    name: String,
    kind: ToolKind,
    input: JsonObject,
): Boolean =
    when (kind) {
        ToolKind.Bash -> input.str("description").isNullOrBlank()
        ToolKind.Search -> name.substringAfterLast('.').lowercase() in setOf("grep", "glob") && input.str("pattern") != null
        ToolKind.Code -> true
        else -> false
    }

/** Lines that say nothing about what the code does: braces, "try {", comments. */
internal fun isTrivialCodeLine(line: String): Boolean =
    line.trimEnd('{', ' ').let { it.isEmpty() || it == "try" || it == "async () =>" } || line.startsWith("//") || line.startsWith("/*")

/** The session folder, for showing paths relative to it. */
val LocalSessionDirectory = androidx.compose.runtime.compositionLocalOf<String?> { null }

private val HOME = Regex("""^/(home/[^/]+|root)(?=/)""")

/** "src/main.kt" inside the session folder, "~/…" inside a home folder, else the path as given. */
internal fun displayPath(
    path: String,
    directory: String?,
): String {
    val dir = directory?.trimEnd('/')?.takeIf { it.isNotEmpty() }
    return when {
        dir != null && path.startsWith("$dir/") -> path.removePrefix("$dir/")
        path.startsWith("./") -> path.removePrefix("./")
        else -> path.replace(HOME, "~")
    }
}

/** The tool's own name, one word: "bash", "webfetch" and "mcp_server_tool" show as "Bash", "Webfetch", "Tool". */
internal fun titleOf(name: String): String =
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
    /** Open a call's details in a bottom sheet instead of expanding the row. */
    val sheet: Boolean = false,
)

val LocalToolDisplay = androidx.compose.runtime.compositionLocalOf { ToolDisplay() }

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
    val state = tool.state
    if (isInterrupted(state)) {
        SessionInterruptedDivider(modifier)
        return
    }
    var open by rememberSaveable(tool.id) { mutableStateOf(false) }
    val kind = kindOf(tool.name)
    val input = inputOf(state)
    val failed = state is ToolState.Error
    val live = state is ToolState.Streaming || state is ToolState.Running
    val content =
        when (state) {
            is ToolState.Completed -> state.content
            is ToolState.Error -> state.content
            else -> emptyList()
        }
    val parts = remember(content) { splitToolContent(content) }
    val metadata =
        when (state) {
            is ToolState.Completed -> state.metadata
            is ToolState.Error -> state.metadata
            is ToolState.Running -> state.metadata
            else -> null
        }
    // While a command runs, the server streams what it printed so far in metadata.output.
    val output = parts.text.ifEmpty { metadata?.str("output").orEmpty() }
    val media = parts.media
    val label = toolLabel(tool.name)
    val title = label?.let { stringResource(it.title) } ?: titleOf(tool.name)
    val icon = label?.icon ?: toolIcon(kind)
    val sessionDir = LocalSessionDirectory.current
    val subtitle = subtitleOf(tool.name, kind, input)?.let { if (kind in FILE_KINDS) displayPath(it, sessionDir) else it }
    val subtitleFont =
        if (subtitleIsCode(tool.name, kind, input)) {
            dev.eightsix.opencode.core.ui
                .ocMonoFamily()
        } else {
            null
        }
    val badge = toolBadge(tool.name, input, metadata, output)
    val sheet = LocalToolDisplay.current.sheet
    val hasBody = kind == ToolKind.Todo || output.isNotBlank() || media.isNotEmpty() || input.isNotEmpty() || failed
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
                    .clickable(enabled = hasBody, role = Role.Button, onClickLabel = actionLabel) {
                        open = !open
                    }.semantics(mergeDescendants = true) { if (hasBody) stateDescription = if (open) expandedText else collapsedText }
                    .padding(horizontal = 16.dp, vertical = if (slim) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (slim) 10.dp else 12.dp),
            ) {
                if (slim) {
                    val tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    if (live) {
                        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { DotMatrixSpinner(Modifier.size(16.dp)) }
                    } else {
                        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides tint) {
                            OcIcon(icon, null, Modifier.size(20.dp))
                        }
                    }
                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        subtitle?.let {
                            Text(
                                it,
                                Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = subtitleFont,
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
                            if (live) LoadingIndicator(Modifier.size(32.dp)) else OcIcon(icon, null, Modifier.size(24.dp))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        subtitle?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = subtitleFont,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                badge?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            OcCollapsible(open && !sheet) {
                SelectionContainer {
                    Column(
                        Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToolBody(tool.name, kind, input, output, state, media)
                    }
                }
            }
        }
    }
    if (sheet && open) {
        dev.eightsix.opencode.core.ui.OcModalSheet(onDismissRequest = { open = false }) {
            Column(Modifier.navigationBarsPadding()) {
                Row(
                    Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OcIcon(icon, null, Modifier.size(24.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        subtitle?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = subtitleFont,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                        }
                    }
                    badge?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val opener = dev.eightsix.opencode.core.ui.LocalPathOpener.current
                // Opening a file from the sheet closes it, so Back returns to the chat.
                androidx.compose.runtime.CompositionLocalProvider(
                    dev.eightsix.opencode.core.ui.LocalPathOpener provides
                        opener?.let { openPath ->
                            { path: String ->
                                open = false
                                openPath(path)
                            }
                        },
                ) {
                    SelectionContainer {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ToolBody(tool.name, kind, input, output, state, media)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolBody(
    name: String,
    kind: ToolKind,
    input: JsonObject,
    output: String,
    state: ToolState,
    media: List<ToolMedia> = emptyList(),
) {
    val fileLang = Syntax.language(input.str("filePath", "path", "file"))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        media.forEach { ToolMediaPreview(it) }
        when (kind) {
            ToolKind.Bash -> {
                input.str("command")?.let { OcCodeBlock("$ $it", language = Syntax.language("sh"), languageLabel = "sh") }
                OcCodeBlock(output, maxHeight = MAX_BODY_HEIGHT)
            }

            ToolKind.Write -> {
                val written = input.str("content")
                if (written != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OcCodeBlock(written, language = fileLang, lineNumbers = true, maxHeight = MAX_BODY_HEIGHT, wrapToggle = true)
                        val path = input.str("filePath", "path", "file")
                        val opener = dev.eightsix.opencode.core.ui.LocalPathOpener.current
                        if (path != null && opener != null) {
                            OcButton(onClick = { opener(path) }, variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Outlined) {
                                Text(stringResource(R.string.tool_open_file))
                            }
                        }
                    }
                } else {
                    InputLines(input, output)
                }
            }

            ToolKind.Edit -> {
                val old = input.str("oldString", "old_string")
                val new = input.str("newString", "new_string")
                if (old != null && new != null) {
                    DiffLines(old.lines().map { "-$it" } + new.lines().map { "+$it" }, fileLang)
                } else if (output.isNotBlank()) {
                    OcCodeBlock(output, language = fileLang, maxHeight = MAX_BODY_HEIGHT)
                } else {
                    InputLines(input, output)
                }
            }

            ToolKind.Todo -> {
                Todos(input["todos"])
            }

            ToolKind.Read -> {
                // Code Mode reports only the input of each inner call, so Read previews the file lazily when expanded.
                val path = input.str("filePath", "path", "file")
                val reader = LocalToolFileReader.current
                val currentReader by rememberUpdatedState(reader)
                val opener = dev.eightsix.opencode.core.ui.LocalPathOpener.current
                var loaded by remember(path) { mutableStateOf<String?>(null) }
                var attempted by remember(path) { mutableStateOf(false) }
                var loading by remember(path) { mutableStateOf(false) }
                LaunchedEffect(path, output) {
                    if (output.isBlank() && state is ToolState.Completed && path != null && currentReader != null && !attempted) {
                        loading = true
                        try {
                            val result =
                                try {
                                    currentReader?.invoke(path)
                                } catch (c: kotlinx.coroutines.CancellationException) {
                                    throw c
                                } catch (_: Throwable) {
                                    null
                                }
                            if (result != null) {
                                loaded = result
                                attempted = true
                            }
                        } finally {
                            loading = false
                        }
                    }
                }
                val text = output.ifBlank { loaded.orEmpty() }
                val numbered = remember(text) { numberedLines(text) }
                when {
                    loading -> {
                        Text(stringResource(R.string.info_loading), style = MaterialTheme.typography.bodySmall)
                    }

                    text.isBlank() -> {
                        InputLines(input, output)
                    }

                    numbered != null -> {
                        OcCodeBlock(
                            numbered.second,
                            language = fileLang,
                            lineNumbers = true,
                            maxHeight = MAX_BODY_HEIGHT,
                            wrapToggle = true,
                        )
                    }

                    else -> {
                        OcCodeBlock(
                            text,
                            language = fileLang,
                            lineNumbers = true,
                            collapseAfter = READ_PREVIEW_LINES,
                            maxHeight = MAX_BODY_HEIGHT,
                            wrapToggle = true,
                        )
                    }
                }
                if (path != null && opener != null && text.isNotBlank()) {
                    OcButton(onClick = { opener(path) }, variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Outlined) {
                        Text(stringResource(R.string.tool_open_file))
                    }
                }
            }

            ToolKind.Search -> {
                val hits = remember(output) { parseHits(output) }
                when {
                    hits.isNotEmpty() -> {
                        FileHits(hits)
                    }

                    name.substringAfterLast('.').lowercase() in setOf("websearch", "codesearch") && output.isNotBlank() -> {
                        MarkdownBox(
                            output,
                        )
                    }

                    else -> {
                        InputLines(input, output)
                    }
                }
            }

            ToolKind.Fetch -> {
                if (output.isNotBlank()) MarkdownBox(output) else InputLines(input, output)
            }

            ToolKind.Code -> {
                input.str("code")?.let { OcCodeBlock(it, language = Syntax.language("ts"), maxHeight = MAX_BODY_HEIGHT) }
                OcCodeBlock(readable(output), maxHeight = MAX_BODY_HEIGHT)
            }

            ToolKind.Question -> {
                QuestionBody(input, state, output)
            }

            else -> {
                if (opencodeTool(name) !=
                    null
                ) {
                    OpencodeBody(name, input, output) { OcCodeBlock(it, maxHeight = MAX_BODY_HEIGHT) }
                } else {
                    InputLines(input, output)
                }
            }
        }
        (state as? ToolState.Error)?.error?.message?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Markdown output (web search, fetched pages) in a bounded, scrollable box. */
@Composable
private fun MarkdownBox(text: String) {
    val scroll = rememberScrollState()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.small) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = MAX_BODY_HEIGHT)
                .containedScroll(scroll)
                .verticalScroll(scroll)
                .padding(12.dp),
        ) {
            dev.eightsix.opencode.core.ui
                .OcMarkdown(text.take(MAX_MARKDOWN))
        }
    }
}

/** The call's arguments as "key: value" lines, then its output. Used when a tool has no richer view. */
@Composable
private fun InputLines(
    input: JsonObject,
    output: String,
) {
    if (input.isNotEmpty()) {
        OcCodeBlock(
            input.entries.joinToString("\n") { (k, v) -> "$k: " + ((v as? JsonPrimitive)?.contentOrNull ?: v.toString()) },
            maxHeight = MAX_BODY_HEIGHT,
        )
    }
    OcCodeBlock(output, maxHeight = MAX_BODY_HEIGHT)
}

@Composable
private fun QuestionBody(
    input: JsonObject,
    state: ToolState,
    output: String,
) {
    val metadata =
        (state as? ToolState.Completed)?.metadata
            ?: (state as? ToolState.Error)?.metadata
    val errorText = (state as? ToolState.Error)?.error?.message.orEmpty()
    val pairs = parseQuestionPairs(input, metadata)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            errorText.contains("dismissed", ignoreCase = true) -> {
                Text(
                    stringResource(R.string.question_dismissed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            pairs != null -> {
                QuestionSummary(pairs)
            }

            else -> {
                OcCodeBlock(output, maxHeight = MAX_BODY_HEIGHT)
            }
        }
    }
}

/** Completed question tool summary: one `surfaceContainerHigh` card per question/answer pair. */
@Composable
internal fun QuestionSummary(pairs: List<Pair<String, List<String>>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        pairs.forEach { (question, answers) ->
            val entries = answers.map { splitRecommended(it).first.trim() }.filter { it.isNotEmpty() }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().testTag("question-summary-card"),
            ) {
                Column(
                    Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        question,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    when {
                        entries.isEmpty() -> {
                            Text(
                                stringResource(R.string.question_no_answer),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        entries.size == 1 -> {
                            Text(
                                entries.single(),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        else -> {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                entries.forEach { answer ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.testTag("question-answer-chip"),
                                    ) {
                                        Text(
                                            answer,
                                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Question tool questions paired with their answers from the completed call metadata. */
internal fun parseQuestionPairs(
    input: JsonObject,
    metadata: JsonObject?,
): List<Pair<String, List<String>>>? {
    val questions =
        (input["questions"] as? JsonArray)
            ?.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                (obj["question"] as? JsonPrimitive)?.contentOrNull
                    ?: (obj["title"] as? JsonPrimitive)?.contentOrNull
            }.orEmpty()
    val answers =
        (metadata?.get("answers") as? JsonArray)
            ?.map { element ->
                when (element) {
                    is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    is JsonPrimitive -> listOfNotNull(element.contentOrNull)
                    else -> emptyList()
                }
            }.orEmpty()
    if (questions.isEmpty() || answers.isEmpty()) return null
    return questions.mapIndexed { index, question -> question to answers.getOrNull(index).orEmpty() }
}

@Composable
private fun ToolMediaPreview(media: ToolMedia) {
    val loader = LocalToolMediaLoader.current
    val currentLoader by rememberUpdatedState(loader)
    var bitmap by remember(media.uri) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(media.uri) { mutableStateOf(true) }
    var failed by remember(media.uri) { mutableStateOf(false) }
    LaunchedEffect(media.uri) {
        loading = true
        failed = false
        val bytes = runCatching { currentLoader?.invoke(media) }.getOrNull()
        val decoded = bytes?.let { withContext(Dispatchers.Default) { decodeImage(it) } }
        bitmap = decoded
        failed = decoded == null
        loading = false
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp), contentAlignment = Alignment.Center) {
            when {
                loading -> {
                    LoadingIndicator(Modifier.size(28.dp))
                }

                bitmap != null -> {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = media.name ?: stringResource(R.string.session_image_preview),
                        modifier = Modifier.fillMaxWidth().padding(6.dp),
                        contentScale = ContentScale.Fit,
                    )
                }

                else -> {
                    Column(
                        Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OcIcon(OcIcons.Image, null, Modifier.size(28.dp))
                        Text(
                            media.name ?: stringResource(R.string.session_image_preview),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (failed) {
                            Text(
                                stringResource(R.string.session_image_unavailable),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun decodeImage(bytes: ByteArray): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
    while (maxDim / sample > MAX_IMAGE_DIM) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}

@Composable
private fun DiffLines(
    lines: List<String>,
    lang: Lang? = null,
) {
    dev.eightsix.opencode.core.ui
        .OcDiffView(lines.take(MAX_DIFF_LINES), language = lang, maxHeight = MAX_BODY_HEIGHT)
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
