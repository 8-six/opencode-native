package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.FileDiff
import dev.eightsix.opencode.core.model.FsEntry
import dev.eightsix.opencode.core.ui.DarkSyntax
import dev.eightsix.opencode.core.ui.LightSyntax
import dev.eightsix.opencode.core.ui.OcEmptyState
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.Syntax
import dev.eightsix.opencode.core.ui.highlightDiff
import dev.eightsix.opencode.core.ui.isDarkSyntaxTheme

/** The status colors of a changed file, as in a code editor's Git panel. */
internal fun statusLetter(status: String): String =
    when (status.lowercase()) {
        "added", "new", "untracked" -> "A"
        "deleted", "removed" -> "D"
        "renamed" -> "R"
        else -> "M"
    }

internal data class ChangeStyle(
    val letter: String,
    val color: Color,
)

@Composable
internal fun changeStyle(status: String): ChangeStyle {
    val dark = isDarkSyntaxTheme()
    return when (status.lowercase()) {
        "added", "new", "untracked" -> ChangeStyle("A", if (dark) Color(0xFF7FD48B) else Color(0xFF1B7F3A))
        "deleted", "removed" -> ChangeStyle("D", if (dark) Color(0xFFFF8A80) else Color(0xFFC62828))
        "renamed" -> ChangeStyle("R", if (dark) Color(0xFF8AB4F8) else Color(0xFF1A5FB4))
        else -> ChangeStyle("M", if (dark) Color(0xFFE5C07B) else Color(0xFF9A6700))
    }
}

/** The git changes as list rows: a summary line, then the files grouped by status, each with its patch one tap away. */
internal fun androidx.compose.foundation.lazy.LazyListScope.changesItems(diffs: List<FileDiff>) {
    val groups = diffs.groupBy { statusLetter(it.status) }.toSortedMap(compareBy { "MADR".indexOf(it) })
    item(key = "summary") {
        Text(
            pluralStr(diffs.size) + "  +" + diffs.sumOf { it.additions } + "  −" + diffs.sumOf { it.deletions },
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    groups.forEach { (letter, files) ->
        item(key = "g$letter") {
            Text(
                groupTitle(letter) + " · " + files.size,
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelLarge,
                color = changeStyle(files.first().status).color,
            )
        }
        items(files, key = { "d" + it.file }) { DiffRow(it) }
    }
}

@Composable
private fun pluralStr(n: Int) = pluralStringResource(R.plurals.changes_files, n, n)

@Composable
private fun groupTitle(letter: String) =
    stringResource(
        when (letter) {
            "A" -> R.string.changes_added
            "D" -> R.string.changes_deleted
            "R" -> R.string.changes_renamed
            else -> R.string.changes_modified
        },
    )

@Composable
private fun DiffRow(diff: FileDiff) {
    var open by rememberSaveable(diff.file) { mutableStateOf(false) }
    val style = changeStyle(diff.status)
    val name = diff.file.substringAfterLast('/')
    val dir = diff.file.substringBeforeLast('/', "")
    Column {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                style.letter,
                Modifier.width(16.dp),
                style = MaterialTheme.typography.labelLarge,
                color = style.color,
                fontWeight = FontWeight.Bold,
            )
            CompositionLocalProvider(LocalContentColor provides style.color) {
                OcIcon(fileIcon(FsEntry(diff.file)), null, Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = style.color,
                )
                if (dir.isNotEmpty()) {
                    Text(
                        dir,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
            }
            if (diff.additions >
                0
            ) {
                Text("+" + diff.additions, style = MaterialTheme.typography.labelMedium, color = changeStyle("added").color)
            }
            if (diff.deletions >
                0
            ) {
                Text("−" + diff.deletions, style = MaterialTheme.typography.labelMedium, color = changeStyle("deleted").color)
            }
        }
        if (open) Patch(diff.patch, diff.file)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}

private data class PatchLine(
    val old: Int?,
    val new: Int?,
    val text: String,
    val kind: Char,
)

private fun parsePatch(patch: String): List<PatchLine> {
    var o = 0
    var n = 0
    val out = mutableListOf<PatchLine>()
    for (line in patch.removeSuffix("\n").lines()) {
        when {
            line.startsWith("@@") -> {
                val m = Regex("""@@ -(\d+)(?:,\d+)? \+(\d+)""").find(line)
                o = m?.groupValues?.get(1)?.toIntOrNull() ?: 0
                n = m?.groupValues?.get(2)?.toIntOrNull() ?: 0
                out += PatchLine(null, null, line, '@')
            }

            line.startsWith("+++") || line.startsWith("---") || line.startsWith("diff ") || line.startsWith("index ") -> {
                Unit
            }

            line.startsWith("\\ No newline at end of file") || line.isEmpty() -> {
                Unit
            }

            line.startsWith("+") -> {
                out += PatchLine(null, n++, line.drop(1), '+')
            }

            line.startsWith("-") -> {
                out += PatchLine(o++, null, line.drop(1), '-')
            }

            else -> {
                out += PatchLine(o++, n++, line.drop(1.coerceAtMost(line.length)), ' ')
            }
        }
    }
    return out
}

@Composable
private fun Patch(
    patch: String,
    file: String,
) {
    val lines = androidx.compose.runtime.remember(patch) { parsePatch(patch) }
    val dark = isDarkSyntaxTheme()
    val addBg = Color(0x332E7D32)
    val delBg = if (dark) Color(0x33C62828) else Color(0x22C62828)
    val addInk = changeStyle("added").color
    val delInk = changeStyle("deleted").color
    val hunkInk = MaterialTheme.colorScheme.primary
    val lang = Syntax.language(file)
    val texts =
        androidx.compose.runtime.remember(lines, lang, dark, addInk, delInk, hunkInk) {
            val colors = if (dark) DarkSyntax else LightSyntax
            val highlighted = highlightDiff(lines.map { it.kind to it.text }, lang, colors)
            lines.mapIndexed { index, l ->
                androidx.compose.ui.text.buildAnnotatedString {
                    when (l.kind) {
                        '@' -> {
                            pushStyle(
                                androidx.compose.ui.text
                                    .SpanStyle(color = hunkInk),
                            )
                            append(l.text)
                            pop()
                        }

                        else -> {
                            val ink =
                                if (l.kind == '+') {
                                    addInk
                                } else if (l.kind == '-') {
                                    delInk
                                } else {
                                    Color.Unspecified
                                }
                            pushStyle(
                                androidx.compose.ui.text
                                    .SpanStyle(color = ink, fontWeight = FontWeight.Bold),
                            )
                            append(if (l.kind == ' ') " " else l.kind.toString())
                            pop()
                            append(" ")
                            append(highlighted[index])
                        }
                    }
                }
            }
        }
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.horizontalScroll(rememberScrollState()).width(IntrinsicSize.Max)) {
            lines.forEachIndexed { i, l ->
                val bg =
                    when (l.kind) {
                        '+' -> addBg
                        '-' -> delBg
                        '@' -> MaterialTheme.colorScheme.surfaceContainerHigh
                        else -> Color.Transparent
                    }
                Row(Modifier.fillMaxWidth().background(bg)) {
                    Gutter(l.old)
                    Gutter(l.new)
                    Text(
                        texts[i],
                        Modifier.padding(end = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun Gutter(n: Int?) {
    Text(
        n?.toString().orEmpty(),
        Modifier.width(36.dp).padding(end = 6.dp),
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.outline,
        textAlign = androidx.compose.ui.text.style.TextAlign.End,
    )
}

@Suppress("unused")
private val keepShape = RoundedCornerShape(0.dp)
