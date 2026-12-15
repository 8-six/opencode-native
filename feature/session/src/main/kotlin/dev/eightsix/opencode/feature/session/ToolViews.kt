package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.FsEntry
import dev.eightsix.opencode.core.ui.Lang
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.ProviderBadge
import dev.eightsix.opencode.core.ui.rememberHighlighted
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

private const val MAX_HITS = 60
private val BODY_MAX = 280.dp

/** "opencode.session.create" and "opencode_session_create" both become "session.create"; null for other tools. */
internal fun opencodeTool(name: String): String? {
    val n = name.lowercase().replace('_', '.')
    return if (n.startsWith("opencode.")) n.removePrefix("opencode.") else null
}

/** Title and icon of a built-in opencode tool, replacing the raw tool name. */
internal data class ToolLabel(
    val title: Int,
    val icon: Int,
)

internal fun toolLabel(name: String): ToolLabel? =
    when (opencodeTool(name)) {
        "models" -> ToolLabel(R.string.session_tool_models, OcIcons.AutoAwesome)
        "session.create" -> ToolLabel(R.string.session_tool_session_create, OcIcons.Chat)
        "session.prompt" -> ToolLabel(R.string.session_tool_session_prompt, OcIcons.Send)
        "session.read" -> ToolLabel(R.string.session_tool_session_read, OcIcons.Forum)
        "session.search" -> ToolLabel(R.string.session_tool_session_search, OcIcons.ManageSearch)
        "session.rename" -> ToolLabel(R.string.session_tool_session_rename, OcIcons.EditNote)
        "session.move" -> ToolLabel(R.string.session_tool_session_move, OcIcons.Folder)
        "session.interrupt" -> ToolLabel(R.string.session_tool_session_interrupt, OcIcons.Stop)
        "worktree.create" -> ToolLabel(R.string.session_tool_worktree_create, OcIcons.AccountTree)
        "worktree.list" -> ToolLabel(R.string.session_tool_worktree_list, OcIcons.AccountTree)
        "worktree.remove" -> ToolLabel(R.string.session_tool_worktree_remove, OcIcons.Delete)
        "artifact.create", "artifact.update" -> ToolLabel(R.string.session_tool_artifact_publish, OcIcons.Share)
        "artifact.read" -> ToolLabel(R.string.session_tool_artifact_read, OcIcons.Article)
        "artifact.delete" -> ToolLabel(R.string.session_tool_artifact_delete, OcIcons.Delete)
        "list.mcp.resources", "read.mcp.resource", "list.mcp.events" -> ToolLabel(R.string.session_tool_mcp, OcIcons.Hub)
        else -> null
    }

private fun JsonObject.text(vararg keys: String): String? =
    keys.firstNotNullOfOrNull { (this[it] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }

/** One-line summary of an opencode tool call's arguments. */
internal fun opencodeSubtitle(
    name: String,
    input: JsonObject,
): String? =
    when (opencodeTool(name)) {
        "models" -> listOfNotNull(input.text("query"), input.text("provider")).joinToString(" · ").ifEmpty { null }
        "session.search" -> input.text("query")
        "session.create" -> input.text("title", "directory")
        "session.prompt" -> input.text("text")
        "session.rename" -> input.text("title")
        "session.move" -> input.text("directory")
        "worktree.create" -> input.text("name")
        "worktree.remove" -> input.text("directory")
        "artifact.create", "artifact.update" -> input.text("title", "id")
        "list.mcp.resources", "list.mcp.events" -> input.text("server")
        "read.mcp.resource" -> input.text("uri")
        else -> input.text("sessionID", "id")
    }

private fun parse(text: String): JsonElement? =
    text
        .trim()
        .takeIf { it.startsWith("{") || it.startsWith("[") }
        ?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() }

private fun JsonElement?.int(): Int? = (this as? JsonPrimitive)?.intOrNull

private val READ_RANGE = Regex("""lines (\d+)\s*-\s*(\d+)""")

/** Short trailing count: "12 matches", "3 files", "lines 1–40", "20 models". */
@Composable
internal fun toolBadge(
    name: String,
    input: JsonObject,
    metadata: JsonObject?,
    output: String,
): String? {
    val tool = name.substringAfterLast('.').lowercase()
    return when {
        tool == "glob" -> {
            metadata?.get("count").int()?.let { pluralStringResource(R.plurals.session_tool_files, it, it) }
        }

        tool == "grep" -> {
            metadata?.get("matches").int()?.let { pluralStringResource(R.plurals.session_tool_matches, it, it) }
        }

        tool == "read" -> {
            READ_RANGE.find(output.lineSequence().firstOrNull().orEmpty())?.let {
                stringResource(R.string.session_tool_lines, it.groupValues[1], it.groupValues[2])
            }
        }

        opencodeTool(name) == "models" -> {
            ((parse(output) as? JsonObject)?.get("total")).int()?.let { pluralStringResource(R.plurals.session_tool_models_count, it, it) }
        }

        opencodeTool(name) == "session.search" -> {
            val obj = parse(output) as? JsonObject
            ((obj?.get("results") ?: obj?.get("sessions")) as? JsonArray)?.size?.let {
                pluralStringResource(R.plurals.session_tool_sessions_count, it, it)
            }
        }

        else -> {
            null
        }
    }
}

/** A file in a search result, with its matching lines. */
internal data class FileHit(
    val path: String,
    val lines: List<Pair<String, String>> = emptyList(),
)

private val GREP_LINE = Regex("""^\s+Line (\d+): ?(.*)$""")

/** Glob prints one path per line; grep prints "path:" then "  Line N: text" lines. Anything else gives an empty list. */
internal fun parseHits(output: String): List<FileHit> {
    val hits = mutableListOf<FileHit>()
    for (line in output.lines()) {
        if (line.isBlank() || line.startsWith("Found ") || line.startsWith("(")) continue
        val match = GREP_LINE.find(line)
        when {
            match != null && hits.isNotEmpty() -> {
                val last = hits.removeAt(hits.lastIndex)
                hits += last.copy(lines = last.lines + (match.groupValues[1] to match.groupValues[2]))
            }

            looksLikePath(line) -> {
                hits += FileHit(line.trim().removeSuffix(":"))
            }

            else -> {
                return emptyList()
            }
        }
    }
    return hits
}

private fun looksLikePath(line: String): Boolean = !line.startsWith(" ") && ' ' !in line.trim() && ('/' in line || '.' in line)

/** Search results as file rows (icon, name, folder) with their matching lines; tapping a file opens it. */
@Composable
internal fun FileHits(hits: List<FileHit>) {
    val open = dev.eightsix.opencode.core.ui.LocalPathOpener.current
    val dir = LocalSessionDirectory.current
    val scroll = rememberScrollState()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.small) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = BODY_MAX)
                .containedScroll(scroll)
                .verticalScroll(scroll)
                .padding(vertical = 4.dp),
        ) {
            hits.take(MAX_HITS).forEach { hit ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clickable(enabled = open != null, role = Role.Button) { open?.invoke(hit.path) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                        OcIcon(fileIcon(FsEntry(hit.path)), null, Modifier.size(18.dp))
                    }
                    Text(hit.path.substringAfterLast('/'), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(
                        displayPath(hit.path, dir).substringBeforeLast('/', ""),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
                hit.lines.forEach { (number, text) ->
                    Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 12.dp, bottom = 2.dp)) {
                        Text(
                            number.padStart(4),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Text(
                            text.trim(),
                            Modifier.padding(start = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (hits.size > MAX_HITS) {
                Text(
                    "+" + (hits.size - MAX_HITS),
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val NUMBERED = Regex("""^(\d+): ?(.*)$""")

/** Read output ("Read file x, lines 1-3" then "N: text" lines) split into line numbers and code; null when it has another shape. */
internal fun numberedLines(output: String): Pair<String, String>? {
    val rows =
        output
            .trimEnd()
            .lines()
            .drop(1)
            .map { NUMBERED.find(it) ?: return null }
    if (rows.isEmpty()) return null
    return rows.joinToString("\n") { it.groupValues[1] } to rows.joinToString("\n") { it.groupValues[2] }
}

/** Code with a line-number gutter that scrolls with it. */
@Composable
internal fun NumberedCode(
    numbers: String,
    code: String,
    lang: Lang?,
) {
    val scroll = rememberScrollState()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.small) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(max = BODY_MAX)
                .containedScroll(scroll)
                .verticalScroll(scroll)
                .padding(vertical = 12.dp),
        ) {
            Text(
                numbers,
                Modifier.padding(start = 12.dp, end = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.outline,
                softWrap = false,
            )
            Text(
                rememberHighlighted(code, lang),
                Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(end = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                softWrap = false,
            )
        }
    }
}

/** Arguments as label / value rows, for calls without a richer view. */
@Composable
internal fun ArgList(input: JsonObject) {
    if (input.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        input.entries.forEach { (key, value) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    key,
                    Modifier.weight(0.3f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    (value as? JsonPrimitive)?.contentOrNull ?: value.toString(),
                    Modifier.weight(0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Body of an opencode.* call: a rich view of the result when there is one, else its arguments and raw output. */
@Composable
internal fun OpencodeBody(
    name: String,
    input: JsonObject,
    output: String,
    raw: @Composable (String) -> Unit,
) {
    val json = remember(output) { parse(output) as? JsonObject }
    val tool = opencodeTool(name)
    val providers = if (tool == "models") json.list("providers") else emptyList()
    val sessions = if (tool == "session.search") json.list("results").ifEmpty { json.list("sessions") } else emptyList()
    when {
        providers.isNotEmpty() -> {
            ModelResults(providers)
        }

        sessions.isNotEmpty() -> {
            SessionResults(sessions)
        }

        else -> {
            ArgList(input)
            raw(output)
        }
    }
}

private fun JsonObject?.list(key: String): List<JsonObject> = (this?.get(key) as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

@Composable
private fun ModelResults(providers: List<JsonObject>) {
    val scroll = rememberScrollState()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.small) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = BODY_MAX)
                .containedScroll(scroll)
                .verticalScroll(scroll)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            providers.forEach { provider ->
                val id = provider.text("id").orEmpty()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProviderBadge(id, size = 18.dp)
                    Text(
                        provider.text("name") ?: id,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                provider.list("models").forEach { model -> ModelRow(model) }
            }
        }
    }
}

@Composable
private fun ModelRow(model: JsonObject) {
    val cost = (model["cost"] as? JsonArray)?.firstOrNull() as? JsonObject
    val input = (cost?.get("input") as? JsonPrimitive)?.doubleOrNull
    val output = (cost?.get("output") as? JsonPrimitive)?.doubleOrNull
    val price =
        when {
            input == null || output == null -> null
            input == 0.0 && output == 0.0 -> stringResource(R.string.session_tool_model_free)
            else -> "$" + price(input) + " / $" + price(output)
        }
    val status = model.text("status")?.takeIf { it != "active" }
    Row(Modifier.fillMaxWidth().padding(start = 26.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(model.text("name") ?: model.text("id").orEmpty(), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(
                listOfNotNull(model.text("id")?.substringAfter('/'), status).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
        }
        price?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun price(value: Double): String = if (value == value.toLong().toDouble()) value.toLong().toString() else "%.2f".format(value)

@Composable
private fun SessionResults(items: List<JsonObject>) {
    val scroll = rememberScrollState()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.small) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = BODY_MAX)
                .containedScroll(scroll)
                .verticalScroll(scroll)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items.forEach { item ->
                Column {
                    Text(
                        item.text("title") ?: item.text("sessionID").orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    item.text("directory")?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                    }
                    (item["matches"] as? JsonArray)?.mapNotNull { (it as? JsonObject)?.text("snippet") }?.take(2)?.forEach {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
